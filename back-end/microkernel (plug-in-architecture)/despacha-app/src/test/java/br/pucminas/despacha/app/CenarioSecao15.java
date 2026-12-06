package br.pucminas.despacha.app;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Section 15.1 through the API: Flor de Ipê in Belo Horizonte, the three carriers on, free shipping from R$ 200. */
public final class CenarioSecao15 {

    public static final String ROTA_POSTAL = """
            {"configuracao": {"ufsVizinhas": "SP,RJ,ES,BA,GO,DF",
              "tabela.LOCAL": "15.90;18.90;26.90;39.90;3.50",
              "tabela.REGIONAL": "22.90;27.50;38.90;59.90;5.00",
              "tabela.NACIONAL": "29.90;36.50;52.90;84.90;7.50"}}""";
    public static final String JATO_EXPRESSO = """
            {"configuracao": {"taxaBase": "18.00", "valorPorKm": "0.035", "valorPorKg": "2.50",
              "fatorRodoviario": "1.3", "pesoMaximoKg": "10", "kmPorDiaUtil": "800"}}""";
    public static final String PONTO_RETIRA = """
            {"configuracao": {"cidadesComPonto": "Belo Horizonte/MG; Salvador/BA; Vitória/ES; Rio de Janeiro/RJ"}}""";
    public static final String COTACAO_A = """
            {"cepDestino": "40140110", "valorPedido": 249.90,
             "pacote": {"comprimentoCm": 30, "larguraCm": 20, "alturaCm": 15, "pesoRealKg": 1.80}}""";
    public static final String COTACAO_B = """
            {"cepDestino": "39400001", "valorPedido": 159.00,
             "pacote": {"comprimentoCm": 40, "larguraCm": 30, "alturaCm": 30, "pesoRealKg": 2.00}}""";

    private final MockMvc mvc;

    public CenarioSecao15(MockMvc mvc) {
        this.mvc = mvc;
    }

    public long montar() throws Exception {
        long lojaId = cadastrarLoja();
        enviar(put("/api/v1/lojas/{id}/plugins/rota-postal", lojaId), ROTA_POSTAL).andExpect(status().isOk());
        enviar(put("/api/v1/lojas/{id}/plugins/jato-expresso", lojaId), JATO_EXPRESSO).andExpect(status().isOk());
        enviar(put("/api/v1/lojas/{id}/plugins/ponto-retira", lojaId), PONTO_RETIRA).andExpect(status().isOk());
        enviar(put("/api/v1/lojas/{id}/regra-frete-gratis", lojaId), """
                {"valorMinimo": 200.00, "modalidade": "DOMICILIO"}""").andExpect(status().isOk());
        return lojaId;
    }

    public long cadastrarLoja() throws Exception {
        return id(enviar(post("/api/v1/lojas"), """
                {"nome": "Flor de Ipê Cosméticos Naturais", "cnpj": "12345678000199", "cepOrigem": "30130-000"}""")
                .andExpect(status().isCreated()));
    }

    public ResultActions cotar(long lojaId, String json) throws Exception {
        return enviar(post("/api/v1/lojas/{id}/cotacoes", lojaId), json);
    }

    public ResultActions enviar(MockHttpServletRequestBuilder requisicao, String json) throws Exception {
        return mvc.perform(requisicao.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    public static long id(ResultActions resultado) throws Exception {
        return lerLong(resultado, "$.id");
    }

    public static long lerLong(ResultActions resultado, String caminho) throws Exception {
        return ((Number) JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), caminho)).longValue();
    }
}
