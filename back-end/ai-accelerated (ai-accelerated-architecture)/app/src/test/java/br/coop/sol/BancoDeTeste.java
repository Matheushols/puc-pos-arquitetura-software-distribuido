package br.coop.sol;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;

/** The same database image as the Compose file. */
@TestConfiguration(proxyBeanMethods = false)
public class BancoDeTeste {

    public static final String IMAGEM = "postgres:16-alpine";

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>(IMAGEM);
    }
}
