package br.pucminas.lastro.api;

import br.pucminas.lastro.BancoDeTeste;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CadastrosApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void limpar() {
        BancoDeTeste.limpar(jdbc);
    }

    @Test
    void cadastraContaComLayoutCsv() throws Exception { // RF01
        enviar(post("/api/v1/contas"), """
                {"apelido": "Banco Horizonte", "codigoBanco": "999", "agencia": "0001", "numero": "12345-6",
                 "layoutCsv": {"separador": ";", "linhasIgnoradas": 1, "colunaData": 1, "colunaHistorico": 2,
                               "colunaValor": 3, "formatoData": "dd/MM/yyyy", "codificacao": "UTF-8"}}""")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/contas/")))
                .andExpect(jsonPath("$.layoutCsv.formatoData").value("dd/MM/yyyy"));
    }

    @Test
    void consultaAContaCadastradaPeloLocation() throws Exception { // RF01
        String local = enviar(post("/api/v1/contas"), """
                {"apelido": "Banco Horizonte", "codigoBanco": "999", "agencia": "0001", "numero": "12345-6"}""")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(URI.create(local).getPath()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apelido").value("Banco Horizonte"))
                .andExpect(jsonPath("$.codigoBanco").value("999"))
                .andExpect(jsonPath("$.numero").value("12345-6"))
                .andExpect(jsonPath("$.layoutCsv").value(nullValue()));
    }

    @Test
    void contaSemCamposObrigatoriosResponde400ComOsCampos() throws Exception {
        enviar(post("/api/v1/contas"), """
                {"apelido": "", "codigoBanco": "999", "agencia": "0001", "numero": "1",
                 "layoutCsv": {"separador": ";;"}}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.detail", containsString("apelido")))
                .andExpect(jsonPath("$.detail", containsString("layoutCsv.separador")));
        mvc.perform(get("/api/v1/contas/{id}", 999_999)).andExpect(status().isNotFound());
    }

    @Test
    void cadastraContatoComNomesNoExtratoNormalizadosETituloParaEle() throws Exception { // RF02, RF03, RF04
        long contatoId = id(enviar(post("/api/v1/contatos"), """
                {"nome": "Padaria Bom Grão", "tipo": "CLIENTE", "nomesNoExtrato": ["Padaria Bom Grão", "bom  grão"]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nomesNoExtrato", contains("PADARIA BOM GRAO", "BOM GRAO"))));

        enviar(post("/api/v1/titulos"), """
                {"contatoId": %d, "tipo": "RECEBER", "descricao": "NF 1022", "categoria": "Receita de vendas",
                 "valor": 890.00, "vencimento": "2026-11-11"}""".formatted(contatoId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.contato.nome").value("Padaria Bom Grão"));

        mvc.perform(get("/api/v1/titulos?status=ABERTO&venceDe=2026-11-01&venceAte=2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].valor").value(890.00));
        mvc.perform(get("/api/v1/titulos?venceDe=2026-12-01")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/v1/titulos?status=PAGO")).andExpect(status().isBadRequest());
    }

    @Test
    void tituloComValorInvalidoOuContatoInexistente() throws Exception {
        enviar(post("/api/v1/titulos"), """
                {"contatoId": 1, "tipo": "RECEBER", "descricao": "X", "categoria": "Y", "valor": -1,
                 "vencimento": "2026-11-11"}""")
                .andExpect(status().isBadRequest());
        enviar(post("/api/v1/titulos"), """
                {"contatoId": 999999, "tipo": "RECEBER", "descricao": "X", "categoria": "Y", "valor": 1,
                 "vencimento": "2026-11-11"}""")
                .andExpect(status().isNotFound());
    }

    @Test
    void cadastraListaEReordenaRegras() throws Exception { // RF05
        long tarifa = id(regra("tarifa", "DEBITO", "Despesas bancárias", true));
        long energia = id(regra("Energia", "DEBITO", "Energia elétrica", false));
        long pix = id(regra("PIX RECEBIDO", "CREDITO", "Receita de vendas", false));

        mvc.perform(get("/api/v1/regras"))
                .andExpect(jsonPath("$[*].texto", contains("TARIFA", "ENERGIA", "PIX RECEBIDO")))
                .andExpect(jsonPath("$[*].prioridade", contains(1, 2, 3)));

        enviar(put("/api/v1/regras/ordem"), "{\"ids\": [%d, %d, %d]}".formatted(pix, tarifa, energia))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/regras"))
                .andExpect(jsonPath("$[*].texto", contains("PIX RECEBIDO", "TARIFA", "ENERGIA")));

        enviar(put("/api/v1/regras/ordem"), "{\"ids\": [%d, %d]}".formatted(pix, tarifa))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Informe todos os ids das regras, cada um uma única vez."));
    }

    private ResultActions regra(String texto, String sentido, String categoria, boolean registrar) throws Exception {
        return enviar(post("/api/v1/regras"), """
                {"texto": "%s", "sentido": "%s", "categoria": "%s", "registrarSemTitulo": %s}"""
                .formatted(texto, sentido, categoria, registrar))
                .andExpect(status().isCreated());
    }

    private ResultActions enviar(MockHttpServletRequestBuilder requisicao,
                                 String json) throws Exception {
        return mvc.perform(requisicao.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long id(ResultActions resultado) throws Exception {
        return ((Number) JsonPath.read(resultado.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
