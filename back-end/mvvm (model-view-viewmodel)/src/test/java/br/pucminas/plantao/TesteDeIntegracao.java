package br.pucminas.plantao;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base of the tests that run the whole application on PostgreSQL. Every test starts on Friday 2026-12-18 at
 * 19:00 in Belo Horizonte, with the sample data of V3 and V4 freshly migrated.
 */
@SpringBootTest
@Import(InfraDeTeste.class)
@ActiveProfiles("teste")
public abstract class TesteDeIntegracao {

    @Autowired
    protected RelogioFalso relogio;

    @Autowired
    private Flyway flyway;

    @BeforeEach
    void bancoDeExemploAsDezenoveHoras() {
        flyway.clean();
        flyway.migrate();
        relogio.ajustar("2026-12-18T19:00");
    }
}
