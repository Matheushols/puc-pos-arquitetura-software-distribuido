package br.pucminas.largada.plataforma.teste;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * The PostgreSQL and the NATS of the cluster, one of each per test JVM, started on first use. Tests use their own
 * ids, so they share the database and the streams without cleaning between them.
 */
public final class Infraestrutura {

    public static final String SEGREDO = "segredo-de-teste";

    private Infraestrutura() {
    }

    private static final class Banco {
        static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

        static {
            POSTGRES.start();
        }
    }

    private static final class Fila {
        static final GenericContainer<?> NATS = new GenericContainer<>("nats:2.10-alpine")
                .withCommand("-js").withExposedPorts(4222)
                .waitingFor(Wait.forLogMessage(".*Server is ready.*", 1));

        static {
            NATS.start();
        }
    }

    public static String natsUrl() {
        return "nats://" + Fila.NATS.getHost() + ":" + Fila.NATS.getMappedPort(4222);
    }

    /** What the cluster gives each service through its environment. */
    public static void registrar(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", Banco.POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", Banco.POSTGRES::getUsername);
        registro.add("spring.datasource.password", Banco.POSTGRES::getPassword);
        registro.add("spring.flyway.url", Banco.POSTGRES::getJdbcUrl);
        registro.add("spring.flyway.user", Banco.POSTGRES::getUsername);
        registro.add("spring.flyway.password", Banco.POSTGRES::getPassword);
        registrarSemBanco(registro);
    }

    /** For a service with no database, such as the receiver of the mats. */
    public static void registrarSemBanco(DynamicPropertyRegistry registro) {
        registro.add("largada.nats-url", Infraestrutura::natsUrl);
        registro.add("largada.cifra-segredo", () -> SEGREDO);
        registro.add("largada.cpf-hash-segredo", () -> SEGREDO);
        registro.add("largada.chaves.organizador", () -> "chave-organizador");
        registro.add("largada.chaves.cronometrista", () -> "chave-cronometrista");
        registro.add("largada.chaves.fotografo", () -> "chave-fotografo");
    }
}
