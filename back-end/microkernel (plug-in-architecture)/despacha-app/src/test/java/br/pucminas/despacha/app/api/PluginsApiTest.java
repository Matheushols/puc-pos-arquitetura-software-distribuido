package br.pucminas.despacha.app.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PluginsApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void listaOsPluginsComVersaoContratoEEsquema() throws Exception { // RF02
        mvc.perform(get("/api/v1/plugins"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(contains("jato-expresso", "ponto-retira", "rota-postal")))
                .andExpect(jsonPath("$[*].versaoContrato").value(everyItem(is("1.0"))))
                .andExpect(jsonPath("$[1].esquemaConfiguracao[0].nome").value("cidadesComPonto"))
                .andExpect(jsonPath("$[1].esquemaConfiguracao[0].obrigatorio").value(true))
                .andExpect(jsonPath("$[1].esquemaConfiguracao[0].secreto").value(false));
    }

    @Test
    void saudeMostraOsDisjuntoresFechados() throws Exception { // RF10
        mvc.perform(get("/api/v1/plugins/saude"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].estado").value(everyItem(is("DISPONIVEL"))))
                .andExpect(jsonPath("$[*].falhasSeguidas").value(everyItem(is(0))));
    }
}
