package br.coop.sol.exemplo;

import br.coop.sol.TesteDeIntegracao;
import br.coop.sol.geracao.Usinas;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 19 from end to end, over HTTP and with the 3,200 subscribers of the cooperative. */
@TesteDeIntegracao
@TestPropertySource(properties = "sol.exemplo.carregar=true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ExemploCompletoIT {

    private static final String FECHAMENTO = "/api/compensacao/Norte Energia/2027-04";
    private static final String DEMONSTRATIVO_DA_CIDA = "/api/demonstrativos/UC-0001-EXEMPLO/2027-04";

    @Autowired
    MockMvc api;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    Usinas usinas;

    /** The copies between modules arrive by event, after the commit of the load. */
    @BeforeEach
    void esperarOsEventos() {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.sql(
                "SELECT count(*) FROM modulith.event_publication WHERE completion_date IS NULL")
                .query(Integer.class).single() == 0);
    }

    @Test
    @Order(1)
    void t02CreditosDaDonaCida() throws Exception {
        assertThat(jdbc.sql("""
                        SELECT round(g.injetada_kwh * p.percentual / 100, 2)::text
                        FROM compensacao.geracao_da_usina g, compensacao.participantes_em(g.usina_id, '2027-04') p
                        WHERE p.numero_uc = 'UC-0001-EXEMPLO' AND g.injetada_kwh = 240900""")
                .query(String.class).single()).isEqualTo("120.45");
    }

    @Test
    @Order(1)
    void listaDeJanaubaDistribui100PorCento() throws Exception {
        var janauba = usinas.todas().stream().filter(u -> u.nome().equals("Janaúba")).findFirst().orElseThrow();

        api.perform(get("/api/usinas/{id}/listas-de-rateio/2027-04/arquivo", janauba.id()).with(operador()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("UC;UC-0001-EXEMPLO;0.05\n")))
                .andExpect(content().string(containsString("TOTAL;2000;100.00\n")));
    }

    @Test
    @Order(2)
    void relatorioInconsistenteNaoGravaNada() throws Exception {
        importar("COMPENSACAO;Norte Energia;2027-04\nUC;UC-DESCONHECIDA;10;0\nTOTAL;1;10")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("/erros/unidades-desconhecidas"));
        importar("COMPENSACAO;Norte Energia;2027-04\nUC;UC-0001-EXEMPLO;120.47;0\nTOTAL;1;120.47")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("/erros/credito-acima-do-gerado"));
        importar("COMPENSACAO;Norte Energia;2027-05\nUC;UC-0001-EXEMPLO;120.45;0\nTOTAL;1;120.45")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/erros/geracao-em-aberto"));

        assertThat(contar("compensacao.compensacao")).isZero();
        api.perform(get(FECHAMENTO).with(operador())).andExpect(status().isNotFound());
    }

    @Test
    @Order(3)
    void importaOMesDaCooperativa() throws Exception {
        importar(SolDoSertao.relatorioDeCompensacao())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("IMPORTADO"))
                .andExpect(jsonPath("$.demonstrativos").value(3200))
                .andExpect(jsonPath("$.pendentes").value(14));

        // Until the approval, the same month can be imported again.
        importar(SolDoSertao.relatorioDeCompensacao()).andExpect(status().isOk())
                .andExpect(jsonPath("$.demonstrativos").value(3200));
    }

    @Test
    @Order(4)
    void t05DemonstrativoDaDonaCida() throws Exception {
        api.perform(get(DEMONSTRATIVO_DA_CIDA).with(cida()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compensadoKwh").value(120.45))
                .andExpect(jsonPath("$.valorPorKwh").value(0.725))
                .andExpect(jsonPath("$.economia").value(87.33))
                .andExpect(jsonPath("$.assinatura").value(74.23))
                .andExpect(jsonPath("$.economiaLiquida").value(13.10))
                .andExpect(jsonPath("$.cobranca").doesNotExist());
    }

    @Test
    @Order(5)
    void t07AssinanteSemCompensacaoFicaPendenteESemCobranca() throws Exception {
        api.perform(post(FECHAMENTO + "/aprovacao").with(operador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("APROVADO"));

        api.perform(get("/api/demonstrativos/UC-0220-EXEMPLO/2027-04").with(operador()))
                .andExpect(jsonPath("$.situacao").value("PENDENTE"))
                .andExpect(jsonPath("$.assinatura").doesNotExist())
                .andExpect(jsonPath("$.cobranca").doesNotExist());
        assertThat(contar("compensacao.cobranca")).isEqualTo(3200 - 14);
    }

    @Test
    @Order(6)
    void fechamentoAprovadoNaoMudaMais() throws Exception {
        api.perform(post(FECHAMENTO + "/aprovacao").with(operador())).andExpect(status().isConflict());
        importar(SolDoSertao.relatorioDeCompensacao()).andExpect(status().isConflict());
        assertThat(contar("compensacao.cobranca")).isEqualTo(3200 - 14);
    }

    @Test
    @Order(7)
    void pagamentoSoComAvisoAssinado() throws Exception {
        String aviso = "{\"idExterno\":\"sol-2027-04-UC-0001-EXEMPLO\",\"situacao\":\"PAGO\"}";

        avisar(aviso, "0".repeat(64)).andExpect(status().isForbidden());
        api.perform(get(DEMONSTRATIVO_DA_CIDA).with(cida())).andExpect(jsonPath("$.cobranca.situacao").value("EMITIDA"));

        avisar(aviso, hmac(aviso)).andExpect(status().isNoContent());
        avisar(aviso, hmac(aviso)).andExpect(status().isNoContent());
        api.perform(get(DEMONSTRATIVO_DA_CIDA).with(cida())).andExpect(jsonPath("$.cobranca.situacao").value("PAGA"));
    }

    @Test
    @Order(8)
    void cadaAssinanteSoVeOQueEhSeu() throws Exception {
        api.perform(get("/api/demonstrativos/UC-0002-EXEMPLO/2027-04").with(cida())).andExpect(status().isForbidden());
        api.perform(get(DEMONSTRATIVO_DA_CIDA)).andExpect(status().isUnauthorized());
        api.perform(get("/api/usinas").with(cida())).andExpect(status().isForbidden());
        importar("qualquer", cida()).andExpect(status().isForbidden());
        // Someone without a password cannot sign in at all.
        api.perform(get("/api/demonstrativos/UC-0002-EXEMPLO/2027-04").with(httpBasic("UC-0002-EXEMPLO", "")))
                .andExpect(status().isUnauthorized());
    }

    /** Section 20: a leaked copy of the database shows no name, CPF or consumption. */
    @Test
    @Order(8)
    void dadosPessoaisCifradosNoBanco() {
        assertThat(jdbc.sql("""
                        SELECT count(*) FROM adesao.assinante a JOIN adesao.unidade_consumidora u ON u.assinante_id = a.id
                        WHERE a.nome_cifrado ILIKE '%cida%' OR a.cpf_hash ~ '^[0-9]{11}$'
                           OR u.consumo_medio_cifrado ~ '^[0-9.]+$'""")
                .query(Integer.class).single()).isZero();
    }

    /** Section 20, as a fitness function over every statement of the month. */
    @Test
    @Order(8)
    void ninguemPagaMaisQue85PorCentoDaEconomia() {
        assertThat(jdbc.sql("""
                        SELECT count(*) FROM compensacao.demonstrativo
                        WHERE assinatura > round(economia * 0.85, 2)""").query(Integer.class).single()).isZero();
    }

    private ResultActions importar(String conteudo) throws Exception {
        return importar(conteudo, operador());
    }

    private ResultActions importar(String conteudo, RequestPostProcessor quem) throws Exception {
        return api.perform(multipart("/api/compensacao/importar")
                .file(new MockMultipartFile("arquivo", conteudo.getBytes("UTF-8"))).with(quem));
    }

    private ResultActions avisar(String corpo, String assinatura) throws Exception {
        return api.perform(post("/api/pagamentos/avisos").contentType(MediaType.APPLICATION_JSON)
                .content(corpo).header("X-Assinatura", assinatura));
    }

    private int contar(String tabela) {
        return jdbc.sql("SELECT count(*) FROM " + tabela).query(Integer.class).single();
    }

    private static RequestPostProcessor operador() {
        return httpBasic("operador", "senha-de-teste");
    }

    private static RequestPostProcessor cida() {
        return httpBasic("UC-0001-EXEMPLO", "senha-de-teste");
    }

    private static String hmac(String corpo) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("segredo-de-teste".getBytes(), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(corpo.getBytes()));
    }
}
