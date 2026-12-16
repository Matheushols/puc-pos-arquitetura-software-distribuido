package br.pucminas.hospeda;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.PostgreSQLContainer;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/**
 * Section 21: PostgreSQL in Testcontainers, the same image as the Compose file, and a WireMock playing the
 * partner's system that receives the webhooks, as {@code parceiro-webhook} does in Compose.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InfraDeTeste {

    /** Without server-side prepared statements, the pools survive the schema being recreated between tests. */
    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine").withUrlParam("prepareThreshold", "0");
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    WireMockServer parceiroWebhook() {
        return new WireMockServer(options().dynamicPort());
    }

    @Bean
    @Primary
    AvisoFalso avisoFalso() {
        return new AvisoFalso();
    }
}
