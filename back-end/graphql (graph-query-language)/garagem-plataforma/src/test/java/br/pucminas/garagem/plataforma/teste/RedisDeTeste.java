package br.pucminas.garagem.plataforma.teste;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;

/** The same Redis image as the Compose file. */
public final class RedisDeTeste {

    private static final int PORTA = 6379;
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7.4-alpine").withExposedPorts(PORTA);

    private RedisDeTeste() {
    }

    public static synchronized void registrar(DynamicPropertyRegistry propriedades) {
        REDIS.start();
        propriedades.add("spring.data.redis.host", REDIS::getHost);
        propriedades.add("spring.data.redis.port", () -> REDIS.getMappedPort(PORTA));
        propriedades.add("spring.data.redis.password", () -> "");
    }
}
