package br.pucminas.balcao.pagamentos;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** PostgreSQL with the initialization script of the Compose file. The events are handed straight to the listeners. */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@AutoConfigureMockMvc
public abstract class Infra {

    protected static final Path RAIZ = Path.of(System.getProperty("balcao.raiz"));
    private static final String SENHA = "teste";
    protected static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>("postgres:16-alpine")
            .withCommand("postgres", "-c", "wal_level=logical")
            .withCopyFileToContainer(MountableFile.forHostPath(RAIZ.resolve("docker/db/servicos")),
                    "/docker-entrypoint-initdb.d");

    static {
        for (String usuario : List.of("ESTOQUE", "PEDIDOS", "PAGAMENTOS", "DESCONTOS", "LOJAS", "DEBEZIUM")) {
            BANCO.withEnv(usuario + "_DB_PASSWORD", SENHA);
        }
        BANCO.start();
    }

    @Autowired
    protected MockMvc http;
    @Autowired
    protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", () -> "jdbc:postgresql://" + BANCO.getHost() + ":"
                + BANCO.getMappedPort(5432) + "/pagamentos");
        registro.add("spring.datasource.username", () -> "pagamentos");
        registro.add("spring.datasource.password", () -> SENHA);
    }

    /** The types published for one order, in sequence. */
    protected List<String> publicados(UUID pedidoId) {
        return jdbc.queryForList("SELECT type FROM outbox WHERE aggregate_id = ? ORDER BY criado_em", String.class,
                pedidoId.toString());
    }

    protected String dadosPublicados(UUID pedidoId, String tipo) {
        return jdbc.queryForObject("SELECT payload -> 'data' FROM outbox WHERE aggregate_id = ? AND type = ?",
                String.class, pedidoId.toString(), tipo);
    }

    protected static String evento(UUID id, String tipo, UUID pedidoId, String dados) {
        return """
                {"specversion":"1.0","id":"%s","source":"/teste","type":"%s","subject":"%s",
                 "time":"2027-03-15T13:03:14Z","datacontenttype":"application/json","data":%s}"""
                .formatted(id, tipo, pedidoId, dados);
    }

    protected static String evento(String tipo, UUID pedidoId, String dados) {
        return evento(UUID.randomUUID(), tipo, pedidoId, dados);
    }
}
