package br.pucminas.lastro.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentacaoApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void oOpenApiListaOsEndpointsDaSecao13() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/contas/{contaId}/importacoes'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/importacoes/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/importacoes/{id}/quarentena'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lancamentos/{id}/conciliar'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/regras/ordem'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/contas/{contaId}/resumo'].get").exists());
    }
}
