package br.pucminas.aval.contratos.api;

import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.Parcela;
import br.pucminas.aval.contratos.assinatura.AssinaturaDoCallback;
import br.pucminas.aval.contratos.persistencia.RepositorioContratos;
import br.pucminas.aval.testes.ExternosSimulados;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serviceUnavailable;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ContratosTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static ExternosSimulados externos = ExternosSimulados.iniciar();

    @DynamicPropertySource
    static void externos(DynamicPropertyRegistry registro) {
        registro.add("aval.contratos.assinatura-url", () -> externos.url() + "/assinatura");
        registro.add("aval.contratos.avisos-url", externos::url);
    }

    @AfterAll
    static void parar() {
        externos.close();
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    AssinaturaDoCallback assinatura;
    @Autowired
    RepositorioContratos repositorio;
    @Autowired
    JdbcClient banco;

    @BeforeEach
    void avisosAceitos() {
        externos.limpar();
        externos.servidor().stubFor(post("/interno/v1/avisos").willReturn(ok()));
    }

    @Test
    void doContratoAoCronograma() throws Exception {
        UUID pedido = UUID.randomUUID();
        String id1 = gerar(pedido).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id2 = gerar(pedido).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(id2).isEqualTo(id1);

        interno("/interno/v1/contratos/" + pedido + "/envelope", "").andExpect(jsonPath("$.envelopeId").value("env-" + pedido));
        interno("/interno/v1/contratos/" + pedido + "/envelope", "").andExpect(jsonPath("$.envelopeId").value("env-" + pedido));
        assertThat(externos.chamadas("/assinatura/v1/envelopes")).hasSize(1);

        ativar(pedido).andExpect(status().isConflict());
        callback("env-" + pedido).andExpect(status().isOk());
        assertThat(statusDoContrato(pedido)).isEqualTo("ASSINADO");
        externos.servidor().verify(postRequestedFor(urlEqualTo("/interno/v1/avisos"))
                .withRequestBody(matchingJsonPath("$.tipo", equalTo("ASSINATURA_CONCLUIDA")))
                .withRequestBody(matchingJsonPath("$.pedidoId", equalTo(pedido.toString()))));

        ativar(pedido).andExpect(status().isOk());
        ativar(pedido).andExpect(status().isOk());
        assertThat(statusDoContrato(pedido)).isEqualTo("ATIVO");
        assertThat(repositorio.parcelasDe(repositorio.doPedido(pedido).id())).hasSize(2);

        interno("/interno/v1/contratos/" + pedido + "/cancelamento", "").andExpect(status().isNoContent());
        assertThat(statusDoContrato(pedido)).isEqualTo("ATIVO");
    }

    @Test
    void callbackForjadoOuNaoConfirmado() throws Exception {
        UUID pedido = UUID.randomUUID();
        gerar(pedido);
        interno("/interno/v1/contratos/" + pedido + "/envelope", "");
        String corpo = "{\"envelopeId\":\"env-%s\",\"status\":\"ASSINADO\"}".formatted(pedido);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/assinaturas/callback")
                        .header("X-Assinatura", "sha256=00").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
        assertThat(statusDoContrato(pedido)).isEqualTo("AGUARDANDO_ASSINATURA");
    }

    @Test
    void avisoQueFalhaVoltaComORetornoDoProvedor() throws Exception {
        UUID pedido = UUID.randomUUID();
        gerar(pedido);
        interno("/interno/v1/contratos/" + pedido + "/envelope", "");
        externos.servidor().stubFor(post("/interno/v1/avisos").willReturn(serviceUnavailable()));
        callback("env-" + pedido).andExpect(status().isServiceUnavailable());
        externos.servidor().stubFor(post("/interno/v1/avisos").willReturn(ok()));
        callback("env-" + pedido).andExpect(status().isOk());
        assertThat(statusDoContrato(pedido)).isEqualTo("ASSINADO");
    }

    @Test
    void compensacoesNaoApagamEArquivamEnvelopeAssinado() throws Exception {
        UUID pedido = UUID.randomUUID();
        gerar(pedido);
        interno("/interno/v1/contratos/" + pedido + "/envelope", "");
        callback("env-" + pedido).andExpect(status().isOk());

        interno("/interno/v1/contratos/" + pedido + "/envelope/cancelamento", "").andExpect(status().isNoContent());
        interno("/interno/v1/contratos/" + pedido + "/cancelamento", "").andExpect(status().isNoContent());
        assertThat(externos.chamadas("/assinatura/v1/envelopes/.*/cancelamento")).isEmpty();
        assertThat(statusDoContrato(pedido)).isEqualTo("CANCELADO");
    }

    @Test
    void envelopeAguardandoECanceladoNoProvedor() throws Exception {
        UUID pedido = UUID.randomUUID();
        gerar(pedido);
        interno("/interno/v1/contratos/" + pedido + "/envelope", "");
        interno("/interno/v1/contratos/" + pedido + "/envelope/cancelamento", "").andExpect(status().isNoContent());
        interno("/interno/v1/contratos/" + pedido + "/envelope/cancelamento", "").andExpect(status().isNoContent());
        externos.servidor().verify(1, postRequestedFor(urlPathMatching("/assinatura/v1/envelopes/.*/cancelamento")));
        callback("env-" + pedido).andExpect(status().isOk());
        assertThat(statusDoContrato(pedido)).isEqualTo("AGUARDANDO_ASSINATURA");
    }

    @Test
    void cancelamentoAntesDoContratoComuta() throws Exception {
        UUID pedido = UUID.randomUUID();
        interno("/interno/v1/contratos/" + pedido + "/cancelamento", "").andExpect(status().isNoContent());
        gerar(pedido).andExpect(status().isOk());
        assertThat(statusDoContrato(pedido)).isEqualTo("CANCELADO");
        interno("/interno/v1/contratos/" + pedido + "/envelope", "").andExpect(status().isConflict());
    }

    private String statusDoContrato(UUID pedido) {
        return banco.sql("SELECT status FROM contrato WHERE pedido_id = :p").param("p", pedido).query(String.class).single();
    }

    private ResultActions gerar(UUID pedido) throws Exception {
        Oferta oferta = new Oferta(new BigDecimal("10000.00"), new BigDecimal("0.0349"), new BigDecimal("0.5093"), 12,
                new BigDecimal("1034.23"), new BigDecimal("1034.26"), new BigDecimal("210.12"), new BigDecimal("9789.88"),
                new BigDecimal("12410.79"), new BigDecimal("2410.79"), new BigDecimal("0.0380"), new BigDecimal("0.5651"),
                LocalDate.of(2026, 12, 14), null);
        return interno("/interno/v1/contratos", json.writeValueAsString(new NovoContrato(pedido, UUID.randomUUID(), oferta)));
    }

    private ResultActions ativar(UUID pedido) throws Exception {
        var parcelas = List.of(
                new Parcela(1, LocalDate.of(2027, 1, 14), 31, new BigDecimal("1034.23"), new BigDecimal("349.00"),
                        new BigDecimal("685.23"), new BigDecimal("9314.77")),
                new Parcela(2, LocalDate.of(2027, 2, 14), 62, new BigDecimal("1034.23"), new BigDecimal("325.09"),
                        new BigDecimal("709.14"), new BigDecimal("8605.63")));
        return interno("/interno/v1/contratos/" + pedido + "/ativacao",
                json.writeValueAsString(new Ativacao(LocalDate.of(2026, 12, 14), parcelas)));
    }

    private ResultActions callback(String envelope) throws Exception {
        String corpo = "{\"envelopeId\":\"%s\",\"status\":\"ASSINADO\"}".formatted(envelope);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/assinaturas/callback")
                .header("X-Assinatura", assinatura.calcular(corpo.getBytes(StandardCharsets.UTF_8)))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions interno(String caminho, String corpo) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(caminho)
                .header("X-Chave-Servico", "chave-servico-local").header("Idempotency-Key", caminho)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
