package br.pucminas.aval.simulador.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SimulacaoControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void simulacaoDoRoteiro() throws Exception {
        mvc.perform(post("/api/v1/simulacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"valor":10000,"prazoMeses":12,"taxaMensal":0.0349,"dataLiberacao":"2026-12-14"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oferta.valorParcela").value(1034.23))
                .andExpect(jsonPath("$.oferta.iof").value(210.12))
                .andExpect(jsonPath("$.oferta.valorLiberado").value(9789.88))
                .andExpect(jsonPath("$.cronograma.length()").value(12));
    }

    @Test
    void foraDosLimites() throws Exception {
        mvc.perform(post("/api/v1/simulacoes").contentType(MediaType.APPLICATION_JSON).content("""
                        {"valor":60000,"prazoMeses":36,"taxaMensal":0.0349}"""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("prazoMeses: deve ser menor que ou igual à 24; valor: deve ser menor que ou igual a 50000.00"));
    }

    @Test
    void rotaInternaExigeChaveDeServico() throws Exception {
        String parametros = """
                {"valor":10000,"prazoMeses":12,"taxaMensal":0.0349,"dataLiberacao":"2026-12-14"}""";
        mvc.perform(post("/interno/v1/ofertas").contentType(MediaType.APPLICATION_JSON).content(parametros))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/interno/v1/ofertas").header("X-Chave-Servico", "chave-servico-local")
                        .contentType(MediaType.APPLICATION_JSON).content(parametros))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oferta.cetAnual").value(0.5651));
    }
}
