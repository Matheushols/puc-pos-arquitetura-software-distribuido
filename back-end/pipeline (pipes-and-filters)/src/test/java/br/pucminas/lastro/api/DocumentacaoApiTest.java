package br.pucminas.lastro.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentacaoApiTest {

    private static final String IMPORTAR = "$.paths['/api/v1/contas/{contaId}/importacoes'].post";
    private static final String PROBLEMA = "application/problem+json";

    @Autowired
    MockMvc mvc;

    @Test
    void oOpenApiListaOsEndpointsDaSecao13() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(IMPORTAR).exists())
                .andExpect(jsonPath("$.paths['/api/v1/importacoes/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/importacoes/{id}/quarentena'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/lancamentos/{id}/conciliar'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/regras/ordem'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/contas/{contaId}/resumo'].get").exists());
    }

    @Test
    void aImportacaoDocumentaO202EOsErrosDaSecao15() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(IMPORTAR + ".responses.keys()").value(
                        containsInAnyOrder("202", "400", "404", "409", "413", "415", "422")))
                .andExpect(jsonPath(IMPORTAR + ".responses.202.content['*/*'].schema.$ref")
                        .value("#/components/schemas/ImportacaoAceitaResponse"));
    }

    @Test
    void osErrosUsamProblemDetails() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(IMPORTAR + ".responses.409.content['" + PROBLEMA + "'].schema.$ref")
                        .value("#/components/schemas/ProblemDetail"))
                .andExpect(jsonPath("$.paths['/api/v1/lancamentos/{id}/conciliar'].post.responses.422.content['"
                        + PROBLEMA + "'].schema.$ref").value("#/components/schemas/ProblemDetail"))
                .andExpect(jsonPath(IMPORTAR + ".responses.400.content['" + PROBLEMA + "'].example.status")
                        .value(400))
                .andExpect(jsonPath(IMPORTAR + ".responses.413.content['" + PROBLEMA + "'].example.title")
                        .value("Arquivo acima de 5 MB ou com mais de 20.000 lançamentos"))
                .andExpect(jsonPath("$.components.schemas.ProblemDetail.properties.detail").exists());
    }

    @Test
    void osCodigosDeSucessoSaoOsQueAApiDevolve() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/contas'].post.responses.keys()").value(
                        containsInAnyOrder("201", "400")))
                .andExpect(jsonPath("$.paths['/api/v1/regras/ordem'].put.responses.keys()").value(
                        containsInAnyOrder("204", "400")))
                .andExpect(jsonPath("$.paths['/api/v1/lancamentos/{id}/conciliar'].post.responses.keys()").value(
                        containsInAnyOrder("200", "400", "404", "409", "422")));
    }
}
