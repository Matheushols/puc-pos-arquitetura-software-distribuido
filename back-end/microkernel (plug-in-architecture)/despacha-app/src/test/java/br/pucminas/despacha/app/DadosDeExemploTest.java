package br.pucminas.despacha.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The dev profile starts with the store of section 15 ready: quote A works right away. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:despacha-exemplo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class DadosDeExemploTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void lojaDoExemploCotaOKitParaSalvador() throws Exception {
        long lojaId = jdbc.queryForObject("select id from loja where cnpj = '12345678000199'", Long.class);

        new CenarioSecao15(mvc).cotar(lojaId, CenarioSecao15.COTACAO_A)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.opcoes[*].precoFinal").value(contains(0.00, 21.40, 66.92)));
    }
}
