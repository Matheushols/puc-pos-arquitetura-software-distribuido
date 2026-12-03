package br.pucminas.rango.presentation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentacaoApiTest {

    private static final String[] CAMINHOS = {
            "/api/v1/restaurantes", "/api/v1/restaurantes/{id}", "/api/v1/restaurantes/{id}/pausa",
            "/api/v1/restaurantes/{id}/itens", "/api/v1/restaurantes/{id}/itens/{itemId}/disponibilidade",
            "/api/v1/restaurantes/{id}/cardapio", "/api/v1/restaurantes/{id}/pedidos",
            "/api/v1/clientes", "/api/v1/clientes/{id}", "/api/v1/clientes/{id}/enderecos",
            "/api/v1/clientes/{id}/pedidos",
            "/api/v1/pedidos", "/api/v1/pedidos/cotacao", "/api/v1/pedidos/{id}", "/api/v1/pedidos/{id}/confirmar",
            "/api/v1/pedidos/{id}/iniciar-preparo", "/api/v1/pedidos/{id}/despachar", "/api/v1/pedidos/{id}/entregar",
            "/api/v1/pedidos/{id}/cancelar", "/api/v1/pedidos/{id}/recusar", "/api/v1/pedidos/{id}/avaliacao",
            "/api/v1/cupons", "/api/v1/cupons/{codigo}"};

    @Autowired
    private MockMvc mvc;

    @Test
    void openApiListaTodosOsEndpoints() throws Exception {
        var resposta = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Rango API"));
        for (String caminho : CAMINHOS) {
            resposta.andExpect(jsonPath("$.paths['%s']".formatted(caminho)).exists());
        }
    }

    @Test
    void swaggerUiEstaDisponivel() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }
}
