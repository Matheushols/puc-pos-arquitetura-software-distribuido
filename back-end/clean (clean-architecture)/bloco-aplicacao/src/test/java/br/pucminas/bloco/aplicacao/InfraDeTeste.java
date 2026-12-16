package br.pucminas.bloco.aplicacao;

import br.pucminas.bloco.casosdeuso.memoria.NotificadorFalso;
import br.pucminas.bloco.casosdeuso.memoria.RelogioFalso;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.PostgreSQLContainer;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/**
 * Section 18.1: PostgreSQL in Testcontainers with the same image as the Compose file, and the boleto provider in
 * WireMock with the same mapping the Compose file mounts. The clock and the e-mails are fakes.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InfraDeTeste {

    @Bean(initMethod = "start", destroyMethod = "stop")
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    WireMockServer provedorDeBoletos() {
        return new WireMockServer(options().dynamicPort().usingFilesUnderDirectory("../docker/wiremock")
                .globalTemplating(true));
    }

    @Bean
    DynamicPropertyRegistrar propriedadesDaInfra(PostgreSQLContainer<?> postgres, WireMockServer provedor) {
        // Without server-side prepared statements the pool survives the schema being recreated between tests.
        return propriedades -> {
            propriedades.add("spring.datasource.url", () -> postgres.getJdbcUrl() + "&prepareThreshold=0");
            propriedades.add("spring.datasource.username", postgres::getUsername);
            propriedades.add("spring.datasource.password", postgres::getPassword);
            propriedades.add("bloco.boleto-url", () -> provedor.baseUrl() + "/boletos");
        };
    }

    @Bean
    @Primary
    RelogioFalso relogioFalso() {
        return new RelogioFalso("2027-01-01T06:00");
    }

    @Bean
    @Primary
    NotificadorFalso notificadorFalso() {
        return new NotificadorFalso();
    }
}
