package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.BancoDeTeste;
import br.pucminas.despacha.app.CenarioSecao15;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 16: every error leaves as Problem Details with the documented status and title. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ErrosDaApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    private CenarioSecao15 cenario;
    private long lojaId;

    @BeforeEach
    void montar() throws Exception {
        BancoDeTeste.limpar(jdbc);
        cenario = new CenarioSecao15(mvc);
        lojaId = cenario.montar();
    }

    @Test
    void pacoteAcimaDeTrintaQuilosAntesDeChamarOsPlugins() throws Exception { // T04
        cenario.cotar(lojaId, """
                {"cepDestino": "40140110", "valorPedido": 100,
                 "pacote": {"comprimentoCm": 30, "larguraCm": 20, "alturaCm": 15, "pesoRealKg": 31}}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Pacote fora dos limites"))
                .andExpect(jsonPath("$.type").value("/erros/pacote-fora-dos-limites"))
                .andExpect(jsonPath("$.instance").value("/api/v1/lojas/%d/cotacoes".formatted(lojaId)));
    }

    @Test
    void cepSemFaixaConhecida() throws Exception { // T05
        cenario.cotar(lojaId, """
                {"cepDestino": "99999-999", "valorPedido": 100,
                 "pacote": {"comprimentoCm": 30, "larguraCm": 20, "alturaCm": 15, "pesoRealKg": 1}}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("CEP não encontrado"));
    }

    @Test
    void campoAusenteOuMalFormadoE400() throws Exception {
        cenario.cotar(lojaId, """
                {"cepDestino": "4014", "pacote": {"comprimentoCm": 30, "larguraCm": 20, "alturaCm": 15}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.detail", containsString("cepDestino")))
                .andExpect(jsonPath("$.detail", containsString("pacote.pesoRealKg")))
                .andExpect(jsonPath("$.detail", containsString("valorPedido")));
        cenario.cotar(lojaId, "{nao e json").andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/cotacoes/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void nenhumaTransportadoraAtendeListaOsMotivos() throws Exception { // T21
        cenario.cotar(lojaId, """
                {"cepDestino": "39400001", "valorPedido": 100,
                 "pacote": {"comprimentoCm": 100, "larguraCm": 60, "alturaCm": 60, "pesoRealKg": 5}}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Nenhuma transportadora atende"))
                .andExpect(jsonPath("$.motivos").value(contains(
                        "Rota Postal: Peso taxado (60.00 kg) acima de 30 kg",
                        "Jato Expresso: Destino não é capital",
                        "Ponto Retira: Maior lado (100 cm) acima de 40 cm")))
                .andExpect(jsonPath("$.detail", containsString("Jato Expresso: Destino não é capital")));
    }

    @Test
    void lojaSemTransportadorasAtivas() throws Exception { // RF04
        for (String plugin : new String[]{"rota-postal", "jato-expresso", "ponto-retira"}) {
            mvc.perform(delete("/api/v1/lojas/{id}/plugins/{plugin}", lojaId, plugin)).andExpect(status().isNoContent());
        }
        cenario.cotar(lojaId, CenarioSecao15.COTACAO_A)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Loja sem transportadoras ativas"));
    }

    @Test
    void ativarRotaPostalSemTabelaDePrecos() throws Exception { // T24
        cenario.enviar(put("/api/v1/lojas/{id}/plugins/rota-postal", lojaId), """
                {"configuracao": {"ufsVizinhas": "SP,RJ"}}""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Configuração inválida"))
                .andExpect(jsonPath("$.detail").value("Rota Postal: O campo tabela.LOCAL é obrigatório."));
    }

    @Test
    void pluginLojaCotacaoEEnvioInexistentes() throws Exception {
        cenario.enviar(put("/api/v1/lojas/{id}/plugins/correio-lunar", lojaId), "{\"configuracao\": {}}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Plugin não instalado"));
        cenario.cotar(999_999, CenarioSecao15.COTACAO_A)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso não encontrado"));
        mvc.perform(get("/api/v1/cotacoes/{id}", 999_999)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/envios/{id}", 999_999)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/envios/{id}/cancelar", 999_999)).andExpect(status().isNotFound());
    }

    @Test
    void lojaComCnpjRepetidoOuCepDeOrigemDesconhecido() throws Exception {
        cenario.enviar(post("/api/v1/lojas"), """
                {"nome": "Outra", "cnpj": "12345678000199", "cepOrigem": "30130000"}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Loja já cadastrada"));
        cenario.enviar(post("/api/v1/lojas"), """
                {"nome": "Outra", "cnpj": "99888777000166", "cepOrigem": "99999999"}""")
                .andExpect(status().isUnprocessableEntity());
        cenario.enviar(post("/api/v1/lojas"), """
                {"nome": "", "cnpj": "123", "cepOrigem": "30130000"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("cnpj: deve ter 14 dígitos; nome: não deve estar em branco"));
        mvc.perform(get("/api/v1/lojas/{id}", lojaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cepOrigem").value("30130000"));
    }

    @Test
    void regraDeFreteGratisInvalida() throws Exception {
        cenario.enviar(put("/api/v1/lojas/{id}/regra-frete-gratis", lojaId), """
                {"valorMinimo": -1, "modalidade": "QUALQUER"}""")
                .andExpect(status().isBadRequest());
        cenario.enviar(put("/api/v1/lojas/{id}/regra-frete-gratis", lojaId), """
                {"valorMinimo": 150, "modalidade": "RETIRADA"}""")
                .andExpect(status().isBadRequest());
        cenario.enviar(put("/api/v1/lojas/{id}/regra-frete-gratis", lojaId), """
                {"valorMinimo": 150, "modalidade": "QUALQUER"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorMinimo").value(150.00))
                .andExpect(jsonPath("$.modalidade").value("QUALQUER"));
    }
}
