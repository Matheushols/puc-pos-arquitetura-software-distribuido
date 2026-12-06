package br.pucminas.lastro;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Starts the whole context: Flyway runs the migrations and Hibernate validates the mappings. */
@SpringBootTest
@ActiveProfiles("test")
class LastroApplicationTest {

    @Test
    void sobeOContextoComOEsquemaValidado() {
    }
}
