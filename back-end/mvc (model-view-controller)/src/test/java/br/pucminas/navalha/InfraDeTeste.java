package br.pucminas.navalha;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Section 19.1: the database tests run on PostgreSQL in Testcontainers, with the same image as the Compose file,
 * because the exclusion constraint does not exist in H2. Mailpit receives the e-mails.
 */
@TestConfiguration(proxyBeanMethods = false)
public class InfraDeTeste {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine");
    }

    @Bean
    Mailpit mailpit() {
        return new Mailpit();
    }

    @Bean
    DynamicPropertyRegistrar smtpDoMailpit(Mailpit mailpit) {
        return propriedades -> {
            propriedades.add("spring.mail.host", mailpit::getHost);
            propriedades.add("spring.mail.port", mailpit::portaSmtp);
        };
    }

    @Bean
    @Primary
    RelogioAjustavel relogioAjustavel() {
        return new RelogioAjustavel();
    }
}
