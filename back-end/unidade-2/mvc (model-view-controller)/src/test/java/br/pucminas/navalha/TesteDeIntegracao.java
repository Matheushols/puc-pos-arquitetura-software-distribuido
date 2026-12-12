package br.pucminas.navalha;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

/**
 * Base of the tests that run the whole application on PostgreSQL. Every test starts on Saturday 2026-12-19 at
 * 08:00 in Belo Horizonte, with the sample data of V3, and the rows it created are removed afterwards.
 */
@SpringBootTest
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
@Sql(scripts = "/limpar.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
public abstract class TesteDeIntegracao {

    public static final String SABADO_8H = "2026-12-19T08:00:00-03:00";

    @Autowired
    protected RelogioAjustavel relogio;

    @BeforeEach
    void sabadoAsOitoHoras() {
        relogio.ajustar(SABADO_8H);
    }
}
