package br.pucminas.plantao;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Section 19.1: PostgreSQL in Testcontainers, the same image as the Compose file. As in the Compose file, the
 * migrations run as the owner of the tables and the application connects as its own user.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InfraDeTeste {

    @Bean
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine").withInitScript("criar-usuario-aplicacao.sql");
    }

    @Bean
    DynamicPropertyRegistrar banco(PostgreSQLContainer<?> postgres) {
        // Without server-side prepared statements, the pool survives the schema being recreated between tests.
        return propriedades -> {
            propriedades.add("spring.datasource.url", () -> postgres.getJdbcUrl() + "&prepareThreshold=0");
            propriedades.add("spring.datasource.username", () -> "plantao_app");
            propriedades.add("spring.datasource.password", () -> "plantao_app");
            propriedades.add("spring.flyway.url", postgres::getJdbcUrl);
            propriedades.add("spring.flyway.user", postgres::getUsername);
            propriedades.add("spring.flyway.password", postgres::getPassword);
        };
    }

    @Bean
    @Primary
    RelogioFalso relogioFalso() {
        return new RelogioFalso(RelogioFalso.em("2026-12-18T19:00"));
    }
}
