package br.pucminas.rango;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RangoApplicationTest {

    @Test
    void contextoSobeComAsMigracoesAplicadas() {
        // Fails if Flyway cannot apply the migrations or Hibernate rejects the schema.
    }
}
