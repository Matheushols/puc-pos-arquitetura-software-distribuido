package br.pucminas.garagem.plataforma.teste;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.PostgreSQLContainer;

/** The same PostgreSQL image as the Compose file, shared by the test classes of a module. */
public final class PostgresDeTeste {

    private static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("garagem").withUsername("garagem").withPassword("garagem");

    private PostgresDeTeste() {
    }

    public static synchronized void registrar(DynamicPropertyRegistry propriedades) {
        BANCO.start();
        propriedades.add("spring.datasource.url", BANCO::getJdbcUrl);
        propriedades.add("spring.datasource.username", BANCO::getUsername);
        propriedades.add("spring.datasource.password", BANCO::getPassword);
    }
}
