package br.pucminas.aval.pagamentos.api;

import br.pucminas.aval.pagamentos.aplicacao.Caixa;
import br.pucminas.aval.testes.CpfsDeTeste;
import br.pucminas.aval.testes.ExternosSimulados;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PagamentosTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static ExternosSimulados externos = ExternosSimulados.iniciar();

    @DynamicPropertySource
    static void externos(DynamicPropertyRegistry registro) {
        registro.add("aval.pagamentos.pix-url", () -> externos.url() + "/pix");
    }

    @AfterAll
    static void parar() {
        externos.close();
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    Caixa caixa;
    @Autowired
    JdbcClient banco;

    @BeforeEach
    void limpar() {
        externos.limpar();
    }

    @Test
    void reservaRepetidaDebitaUmaVezELiberacaoDevolve() throws Exception {
        UUID pedido = UUID.randomUUID();
        BigDecimal antes = caixa.saldoDisponivel();
        String id1 = reservar(pedido, "10000").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String id2 = reservar(pedido, "10000").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(id2).isEqualTo(id1);
        assertThat(caixa.saldoDisponivel()).isEqualByComparingTo(antes.subtract(new BigDecimal("10000")));

        liberar(pedido).andExpect(status().isNoContent());
        liberar(pedido).andExpect(status().isNoContent());
        assertThat(caixa.saldoDisponivel()).isEqualByComparingTo(antes);
    }

    @Test
    void liberacaoAntesDaReservaComuta() throws Exception {
        UUID pedido = UUID.randomUUID();
        BigDecimal antes = caixa.saldoDisponivel();
        liberar(pedido).andExpect(status().isNoContent());
        reservar(pedido, "10000").andExpect(status().isOk());
        assertThat(caixa.saldoDisponivel()).isEqualByComparingTo(antes);
        assertThat(statusDaReserva(pedido)).isEqualTo("LIBERADA");
    }

    @Test
    void caixaInsuficiente() throws Exception {
        reservar(UUID.randomUUID(), "999999999").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void pixPagoUsaAReserva() throws Exception {
        UUID pedido = UUID.randomUUID();
        reservar(pedido, "10000");
        depositar(pedido, "lucas@ok", pedido + ":pix:1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAGO"));
        assertThat(statusDaReserva(pedido)).isEqualTo("UTILIZADA");
        String cifrada = banco.sql("SELECT chave_destino_cifrada FROM transferencia_pix WHERE chave_idempotencia = :c")
                .param("c", pedido + ":pix:1").query(String.class).single();
        assertThat(cifrada).doesNotContain("lucas");
        BigDecimal saldo = caixa.saldoDisponivel();
        liberar(pedido).andExpect(status().isNoContent());
        assertThat(caixa.saldoDisponivel()).isEqualByComparingTo(saldo);
    }

    @Test
    void t16DepositoRepetidoGeraUmUnicoPix() throws Exception {
        UUID pedido = UUID.randomUUID();
        reservar(pedido, "10000");
        String chave = pedido + ":pix:1";
        List<Callable<String>> chamadas = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            chamadas.add(() -> depositar(pedido, "lucas@ok", chave).andReturn().getResponse().getContentAsString());
        }
        List<String> respostas = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<String> resposta : executor.invokeAll(chamadas)) {
                respostas.add(resposta.get());
            }
        }
        assertThat(respostas).hasSize(8).allMatch(r -> r.equals(respostas.getFirst()) && r.contains("PAGO"));
        assertThat(externos.chamadas("/pix/v1/transferencias")).hasSize(1);
        assertThat(banco.sql("SELECT count(*) FROM transferencia_pix WHERE chave_idempotencia = :c")
                .param("c", chave).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void falhaDefinitivaENovaChave() throws Exception {
        UUID pedido = UUID.randomUUID();
        reservar(pedido, "10000");
        depositar(pedido, "marta@encerrada", pedido + ":pix:1")
                .andExpect(jsonPath("$.status").value("FALHA_DEFINITIVA"))
                .andExpect(jsonPath("$.motivo").value("CONTA_ENCERRADA: A conta de destino foi encerrada"));
        assertThat(statusDaReserva(pedido)).isEqualTo("RESERVADA");
        depositar(pedido, "marta@ok", pedido + ":pix:2").andExpect(jsonPath("$.status").value("PAGO"));
    }

    @Test
    void falhaTemporariaResponde503ENaoRegistra() throws Exception {
        UUID pedido = UUID.randomUUID();
        reservar(pedido, "10000");
        String chave = pedido + ":pix:1";
        depositar(pedido, "marta@instavel", chave).andExpect(status().isServiceUnavailable());
        depositar(pedido, "marta@instavel", chave).andExpect(status().isServiceUnavailable());
        depositar(pedido, "marta@instavel", chave).andExpect(jsonPath("$.status").value("PAGO"));
    }

    @Test
    void depositoSemReservaOuLiberada() throws Exception {
        depositar(UUID.randomUUID(), "x@ok", "k1").andExpect(status().isNotFound());
        UUID pedido = UUID.randomUUID();
        reservar(pedido, "1000");
        liberar(pedido);
        depositar(pedido, "x@ok", pedido + ":pix:1").andExpect(status().isConflict());
    }

    @Test
    void semChaveDeIdempotencia() throws Exception {
        mvc.perform(post("/interno/v1/caixa/reservas").header("X-Chave-Servico", "chave-servico-local")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pedidoId\":\"%s\",\"valor\":1}".formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
    }

    private String statusDaReserva(UUID pedido) {
        return banco.sql("SELECT status FROM reserva_caixa WHERE pedido_id = :p").param("p", pedido)
                .query(String.class).single();
    }

    private ResultActions reservar(UUID pedido, String valor) throws Exception {
        return interno("/interno/v1/caixa/reservas", pedido + ":caixa",
                "{\"pedidoId\":\"%s\",\"valor\":%s}".formatted(pedido, valor));
    }

    private ResultActions liberar(UUID pedido) throws Exception {
        return interno("/interno/v1/caixa/reservas/" + pedido + "/liberacao", pedido + ":caixa:liberacao", "");
    }

    private ResultActions depositar(UUID pedido, String chave, String idempotencia) throws Exception {
        return interno("/interno/v1/pix", idempotencia, """
                {"pedidoId":"%s","cpf":"%s","chave":"%s","valor":9789.88}""".formatted(pedido, CpfsDeTeste.SCORE_660, chave));
    }

    private ResultActions interno(String caminho, String idempotencia, String corpo) throws Exception {
        return mvc.perform(post(caminho).header("X-Chave-Servico", "chave-servico-local")
                .header("Idempotency-Key", idempotencia)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
