package br.pucminas.balcao.catalogo;

import br.pucminas.balcao.catalogo.legado.OuvintesDoLegado;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.time.Duration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CatalogoIT {

    private static final GenericContainer<?> OPENSEARCH = new GenericContainer<>("opensearchproject/opensearch:2.18.0")
            .withEnv("discovery.type", "single-node")
            .withEnv("DISABLE_SECURITY_PLUGIN", "true")
            .withEnv("DISABLE_INSTALL_DEMO_CONFIG", "true")
            .withEnv("OPENSEARCH_JAVA_OPTS", "-Xms512m -Xmx512m")
            .withExposedPorts(9200)
            .waitingFor(Wait.forHttp("/_cluster/health").forPort(9200).withStartupTimeout(Duration.ofMinutes(3)));

    @Autowired
    MockMvc http;
    @Autowired
    OuvintesDoLegado legado;

    @DynamicPropertySource
    static void opensearch(DynamicPropertyRegistry registro) {
        OPENSEARCH.start();
        registro.add("balcao.opensearch-url", CatalogoIT::endereco);
    }

    private static String endereco() {
        return "http://" + OPENSEARCH.getHost() + ":" + OPENSEARCH.getFirstMappedPort();
    }

    @BeforeAll
    void produtosDoLegado() {
        produto("7891000100103", "Arteris 50 mg, 30 comprimidos", "Losartana Potássica", "pressão alta", "N", "S", 10);
        preco("7891000100103", "89.9000", 11);
        produto("7891000100301", "Dipirona Sódica 500 mg", "Dipirona Monoidratada", "dor de cabeça, febre", "N", "N", 12);
        preco("7891000100301", "6.4912", 13);
        preco("7891000100400", "11.9000", 14);
        produto("7891000100400", "Ácido Acetilsalicílico 100 mg", "Ácido Acetilsalicílico", "dor, febre", "N", "N", 15);
        produto("7891000100608", "Serenil 2 mg", "Clonazepam", "ansiedade", "C", "S", 16);
        preco("7891000100608", "24.3000", 17);
        produto("7891000100999", "Ainda sem preço", null, null, "N", "N", 18);
        produto("7891000100301", "Nome antigo", null, null, "N", "N", 5);
        preco("7891000100301", "1.0000", 5);
        atualizarIndice();
    }

    @Test
    void t03BuscaComErroDeDigitacao() throws Exception {
        buscar("arteiris 50").andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.produtos[0].nome").value("Arteris 50 mg, 30 comprimidos"))
                .andExpect(jsonPath("$.produtos[0].preco").value(89.90))
                .andExpect(jsonPath("$.produtos[0].classe").value("RECEITA_SIMPLES"));
    }

    @Test
    void buscaPorNomeParcialSinonimoPrincipioAtivoESintoma() throws Exception {
        buscar("dipirona").andExpect(jsonPath("$.produtos[0].sku").value("7891000100301"));
        buscar("AAS").andExpect(jsonPath("$.produtos[0].sku").value("7891000100400"));
        buscar("losartana").andExpect(jsonPath("$.produtos[0].sku").value("7891000100103"));
        buscar("dores de cabeca").andExpect(jsonPath("$.produtos[0].sku").value("7891000100301"));
    }

    @Test
    void controleEspecialApareceSemVendaPeloApp() throws Exception {
        buscar("clonazepam").andExpect(jsonPath("$.produtos[0].vendivelPeloApp").value(false))
                .andExpect(jsonPath("$.produtos[0].preco").value(24.30));
    }

    @Test
    void mudancaAtrasadaNaoVoltaNomeNemPreco() throws Exception {
        http.perform(get("/api/produtos/7891000100301"))
                .andExpect(jsonPath("$.nome").value("Dipirona Sódica 500 mg"))
                .andExpect(jsonPath("$.preco").value(6.50));
    }

    @Test
    void produtoSemPrecoOuApagadoNaoAparece() throws Exception {
        http.perform(get("/api/produtos/7891000100999")).andExpect(status().isNotFound());
        produto("7891000100888", "Vai sair de linha", null, null, "N", "N", 20);
        preco("7891000100888", "5.0000", 21);
        legado.produto(mudanca("d", "{\"cd_ean\":\"7891000100888\"}", "null", 22));
        atualizarIndice();
        http.perform(get("/api/produtos/7891000100888")).andExpect(status().isNotFound());
    }

    @Test
    void variosProdutosEmUmaChamadaELimiteDaPagina() throws Exception {
        http.perform(get("/api/produtos").param("skus", "7891000100103,7891000100301"))
                .andExpect(jsonPath("$.length()").value(2));
        http.perform(get("/api/busca").param("q", "dor").param("tamanho", "51")).andExpect(status().isBadRequest());
    }

    private ResultActions buscar(String texto) throws Exception {
        return http.perform(get("/api/busca").param("q", texto));
    }

    private void produto(String sku, String nome, String principio, String indicacao, String controle, String receita,
                         long posicao) {
        legado.produto(mudanca("u", "null", """
                {"cd_ean":"%s","ds_produto":"%s","ds_principio_ativo":%s,"ds_marca":null,"ds_indicacao":%s,
                 "tp_controle":"%s","fl_receita":"%s"}"""
                .formatted(sku, nome, texto(principio), texto(indicacao), controle, receita), posicao));
    }

    private void preco(String sku, String valor, long posicao) {
        legado.preco(mudanca("u", "null", "{\"cd_ean\":\"%s\",\"vl_preco\":\"%s\"}".formatted(sku, valor), posicao));
    }

    private static String texto(String valor) {
        return valor == null ? "null" : "\"" + valor + "\"";
    }

    private static String mudanca(String operacao, String antes, String depois, long posicao) {
        return "{\"op\":\"%s\",\"before\":%s,\"after\":%s,\"source\":{\"lsn\":%d,\"ts_ms\":1}}"
                .formatted(operacao, antes, depois, posicao);
    }

    private static void atualizarIndice() {
        RestClient.create(endereco()).post().uri("/produtos/_refresh").retrieve().toBodilessEntity();
    }
}
