package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Topico;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.MountableFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * PostgreSQL, Kafka and Redis for tests, with the images of section 20.1 (section 20.9). One set per JVM, so each
 * Maven module pays the start-up once. The databases come from the same init script Docker Compose mounts.
 */
public final class InfraVolta {

    public static final String SENHA_SERVICOS = "volta-teste";
    public static final String SENHA_REDIS = "redis-teste";
    private static final String SCRIPT_INICIAL = "01_bancos_e_usuarios.sql";
    private static final int PORTA_REDIS = 6379;

    private static InfraVolta instancia;

    private final PostgreSQLContainer<?> postgres;
    private final KafkaContainer kafka;
    private final GenericContainer<?> redis;

    private InfraVolta(PostgreSQLContainer<?> postgres, KafkaContainer kafka, GenericContainer<?> redis) {
        this.postgres = postgres;
        this.kafka = kafka;
        this.redis = redis;
    }

    public static synchronized InfraVolta iniciar() {
        if (instancia == null) {
            instancia = new InfraVolta(novoPostgres(), novoKafka(), novoRedis());
            List.of(instancia.postgres, instancia.kafka, instancia.redis).parallelStream().forEach(GenericContainer::start);
            instancia.criarTopicos();
        }
        return instancia;
    }

    /** Points a Spring test at the database of one service, at Kafka and at Redis. */
    public void registrar(DynamicPropertyRegistry registro, String banco, String usuario) {
        propriedades(banco, usuario).forEach((nome, valor) -> registro.add(nome, () -> valor));
    }

    public Map<String, String> propriedades(String banco, String usuario) {
        return Map.of(
                "spring.datasource.url", urlDoBanco(banco),
                "spring.datasource.username", usuario,
                "spring.datasource.password", SENHA_SERVICOS,
                "spring.kafka.bootstrap-servers", kafka(),
                "spring.data.redis.host", redis.getHost(),
                "spring.data.redis.port", String.valueOf(redis.getMappedPort(PORTA_REDIS)),
                "spring.data.redis.password", SENHA_REDIS);
    }

    public String urlDoBanco(String banco) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
    }

    public String kafka() {
        return kafka.getBootstrapServers();
    }

    /** Section 11.4: wiping Redis at any moment must not cause errors. */
    public void limparRedis() {
        executarNoRedis("FLUSHALL");
    }

    /** A paused container keeps its port but answers nothing: every command times out, as with a Redis that died. */
    public void pausarRedis() {
        redis.getDockerClient().pauseContainerCmd(redis.getContainerId()).exec();
    }

    public void retomarRedis() {
        redis.getDockerClient().unpauseContainerCmd(redis.getContainerId()).exec();
    }

    public void pausarKafka() {
        kafka.getDockerClient().pauseContainerCmd(kafka.getContainerId()).exec();
    }

    public void retomarKafka() {
        kafka.getDockerClient().unpauseContainerCmd(kafka.getContainerId()).exec();
    }

    private void executarNoRedis(String... comando) {
        List<String> linha = new ArrayList<>(List.of("redis-cli", "-a", SENHA_REDIS, "--no-auth-warning"));
        linha.addAll(List.of(comando));
        try {
            redis.execInContainer(linha.toArray(String[]::new));
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao executar no Redis: " + String.join(" ", comando), e);
        }
    }

    /** The same topics as docker/kafka/criar-topicos.sh: 6 partitions per area, 1 per DLQ. */
    private void criarTopicos() {
        List<NewTopic> topicos = new ArrayList<>();
        for (Topico topico : Topico.values()) {
            topicos.add(new NewTopic(topico.nome(), Topico.PARTICOES, (short) 1));
            topicos.add(new NewTopic(topico.dlq(), 1, (short) 1));
        }
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka()))) {
            admin.createTopics(topicos).all().get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Falha ao criar os tópicos.", e);
        }
    }

    private static PostgreSQLContainer<?> novoPostgres() {
        return new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("volta_admin")
                .withUsername("volta_admin")
                .withPassword("volta_admin")
                .withEnv("VOLTA_DB_PASSWORD", SENHA_SERVICOS)
                .withCopyFileToContainer(MountableFile.forClasspathResource("volta-testes/db/init/" + SCRIPT_INICIAL),
                        "/docker-entrypoint-initdb.d/" + SCRIPT_INICIAL);
    }

    /**
     * Kafka 3.9 refuses to format its storage when the controller listener would be advertised as 0.0.0.0, which is
     * what Testcontainers configures; the controller only talks inside the container, so it listens on localhost.
     */
    private static KafkaContainer novoKafka() {
        return new KafkaContainer("apache/kafka:3.9.0")
                .withEnv("KAFKA_LISTENERS", "PLAINTEXT://0.0.0.0:9092,BROKER://0.0.0.0:9093,CONTROLLER://localhost:9094");
    }

    private static GenericContainer<?> novoRedis() {
        return new GenericContainer<>("redis:7.4-alpine")
                .withCommand("redis-server", "--requirepass", SENHA_REDIS, "--appendonly", "no")
                .withExposedPorts(PORTA_REDIS);
    }
}
