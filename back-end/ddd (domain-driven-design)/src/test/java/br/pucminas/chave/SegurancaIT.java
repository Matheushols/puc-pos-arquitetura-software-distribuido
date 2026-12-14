package br.pucminas.chave;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.plataforma.webhooks.VerificadorDeAssinatura;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 20: access control, forged webhooks, encrypted personal data and the integrity of the rent reviews. */
@AutoConfigureMockMvc
class SegurancaIT extends TesteDeIntegracao {

    private static final String SENHA = "senha-de-teste";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private VerificadorDeAssinatura verificador;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ApplicationEventPublisher eventos;

    @Autowired
    private TransactionTemplate transacao;

    @Autowired
    private ContratosFinanceiros contratosFinanceiros;

    @Test
    void semCredenciaisNaoEntra() throws Exception {
        mvc.perform(get("/api/v1/anuncios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/anuncios").with(httpBasic("carla", "senha-errada")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void webhookSemAssinaturaValidaEhRecusado() throws Exception {
        String corpo = """
                {"event": "charge.paid", "charge_id": "%s", "paid_at": "2027-02-10", "amount_cents": 153548}"""
                .formatted(UUID.randomUUID());
        mvc.perform(post("/webhooks/pagamento").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/webhooks/pagamento").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header(VerificadorDeAssinatura.CABECALHO, verificador.assinar(corpo + " ")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void soAsPartesVeemAsFinancasDoContrato() throws Exception {
        ContratoAssinado assinado = ContratoAssinadoDoExemplo.para(AnuncioId.novo());
        transacao.executeWithoutResult(s -> eventos.publishEvent(assinado));
        await().atMost(Duration.ofSeconds(10))
                .until(() -> contratosFinanceiros.porId(assinado.contratoId()).isPresent());

        mvc.perform(get("/api/v1/contratos/{id}/cobrancas", assinado.contratoId().valor())
                .with(httpBasic("carla", SENHA))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/contratos/{id}/cobrancas", assinado.contratoId().valor())
                .with(httpBasic("bruno", SENHA))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/contratos/{id}/caucao", assinado.contratoId().valor())
                .with(httpBasic("diana", SENHA))).andExpect(status().isForbidden());
    }

    @Test
    void soAOperacaoRodaOsJobs() throws Exception {
        mvc.perform(post("/admin/financeiro/cobrancas").with(httpBasic("carla", SENHA)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/locacao/reajustes").with(httpBasic("marina", SENHA)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/financeiro/cobrancas").with(httpBasic("operacao", SENHA)))
                .andExpect(status().isOk());
    }

    /** The income is seen only by the analyst and is stored encrypted (LGPD). */
    @Test
    void rendaSoParaOAnalistaECifradaNoBanco() throws Exception {
        String anuncio = criar("antonio", "/api/v1/anuncios", """
                {"logradouro": "Rua Pernambuco, 1000, apto 302", "bairro": "Funcionários",
                 "cidade": "Belo Horizonte", "quartos": 2, "areaM2": 68, "valorPedido": 2800.00}""");
        String proposta = criar("carla", "/api/v1/anuncios/" + anuncio + "/propostas", """
                {"valor": 2800.00, "entradaDesejada": "2027-01-15"}""");
        mvc.perform(post("/api/v1/propostas/{id}/aceite", proposta).with(httpBasic("antonio", SENHA)))
                .andExpect(status().isOk());
        String rendas = """
                {"rendas": [{"titular": "INQUILINO", "cpf": "529.982.247-25", "valor": 9500.00}]}""";

        mvc.perform(post("/api/v1/propostas/{id}/analise", proposta).with(httpBasic("carla", SENHA))
                .contentType(MediaType.APPLICATION_JSON).content(rendas)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/propostas/{id}/analise", proposta).with(httpBasic("marina", SENHA))
                .contentType(MediaType.APPLICATION_JSON).content(rendas)).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/propostas/{id}/analise", proposta).with(httpBasic("antonio", SENHA)))
                .andExpect(status().isForbidden());

        String gravado = jdbc.sql("""
                        SELECT renda_total_cifrada || coalesce(rendas_cifradas, '') FROM locacao.analise_inquilino
                         WHERE proposta_id = ?::uuid""")
                .param(proposta).query(String.class).single();
        assertThat(gravado).doesNotContain("9500").doesNotContain("52998224725").doesNotContain("529.982.247-25");
    }

    /** The application's database user can add a rent review but never change or delete one. */
    @Test
    void usuarioDaAplicacaoNaoAlteraReajustes() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE locacao.reajuste SET novo_valor = 1").update())
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM locacao.reajuste").update())
                .isInstanceOf(DataAccessException.class).rootCause().hasMessageContaining("permission denied");
    }

    private String criar(String login, String caminho, String corpo) throws Exception {
        String resposta = mvc.perform(post(caminho).with(httpBasic(login, SENHA))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(resposta).get("id").asText();
    }
}
