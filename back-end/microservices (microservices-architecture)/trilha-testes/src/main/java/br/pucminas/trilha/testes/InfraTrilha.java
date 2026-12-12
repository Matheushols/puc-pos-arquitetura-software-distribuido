package br.pucminas.trilha.testes;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.MountableFile;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Section 20.1: each service against its own kind of database and Kafka, with the images of the Compose file.
 * Containers start on first use and live for the whole JVM, so a Maven module pays each start-up once.
 */
public final class InfraTrilha {

    public static final String SENHA_SERVICOS = "trilha-teste";
    public static final String SENHA_REDIS = "redis-teste";
    public static final List<String> TOPICOS =
            List.of("catalogo", "assinaturas", "aprendizado", "certificados", "avaliacoes", "repasses");
    public static final int PARTICOES = 6;
    private static final String SCRIPT_INICIAL = "01_bancos.sql";
    private static final int PORTA_REDIS = 6379;
    private static final int PORTA_OPENSEARCH = 9200;

    private static PostgreSQLContainer<?> postgres;
    private static KafkaContainer kafka;
    private static GenericContainer<?> redis;
    private static MongoDBContainer mongo;
    private static GenericContainer<?> opensearch;

    private InfraTrilha() {
    }

    /** Points a Spring test at the database of one service and at Kafka. */
    public static void postgresEKafka(DynamicPropertyRegistry registro, String banco, String usuario) {
        PostgreSQLContainer<?> banco_ = postgres();
        registro.add("spring.datasource.url",
                () -> "jdbc:postgresql://" + banco_.getHost() + ":" + banco_.getMappedPort(5432) + "/" + banco);
        registro.add("spring.datasource.username", () -> usuario);
        registro.add("spring.datasource.password", () -> SENHA_SERVICOS);
        kafka(registro);
    }

    public static void kafka(DynamicPropertyRegistry registro) {
        String endereco = kafka();
        registro.add("spring.kafka.bootstrap-servers", () -> endereco);
    }

    public static void redis(DynamicPropertyRegistry registro) {
        GenericContainer<?> conteiner = conteinerRedis();
        registro.add("spring.data.redis.host", conteiner::getHost);
        registro.add("spring.data.redis.port", () -> conteiner.getMappedPort(PORTA_REDIS));
        registro.add("spring.data.redis.password", () -> SENHA_REDIS);
    }

    public static void mongo(DynamicPropertyRegistry registro, String banco) {
        MongoDBContainer conteiner = conteinerMongo();
        registro.add("spring.data.mongodb.uri", () -> conteiner.getReplicaSetUrl(banco));
    }

    public static String opensearch() {
        synchronized (InfraTrilha.class) {
            if (opensearch == null) {
                opensearch = new GenericContainer<>("opensearchproject/opensearch:2.18.0")
                        .withEnv("discovery.type", "single-node")
                        .withEnv("DISABLE_SECURITY_PLUGIN", "true")
                        .withEnv("DISABLE_INSTALL_DEMO_CONFIG", "true")
                        .withEnv("OPENSEARCH_JAVA_OPTS", "-Xms512m -Xmx512m")
                        .withExposedPorts(PORTA_OPENSEARCH)
                        .waitingFor(Wait.forHttp("/_cluster/health").forPort(PORTA_OPENSEARCH)
                                .withStartupTimeout(Duration.ofMinutes(3)));
                opensearch.start();
            }
        }
        return "http://" + opensearch.getHost() + ":" + opensearch.getMappedPort(PORTA_OPENSEARCH);
    }

    /** A paused container keeps its port but answers nothing, as a database or index that died. */
    public static void pausar(GenericContainer<?> conteiner) {
        conteiner.getDockerClient().pauseContainerCmd(conteiner.getContainerId()).exec();
    }

    public static void retomar(GenericContainer<?> conteiner) {
        conteiner.getDockerClient().unpauseContainerCmd(conteiner.getContainerId()).exec();
    }

    public static GenericContainer<?> conteinerOpensearch() {
        opensearch();
        return opensearch;
    }

    /** Section 10.2: wiping Redis at any moment must not lose data (T19). */
    public static void limparRedis() {
        try {
            conteinerRedis().execInContainer("redis-cli", "-a", SENHA_REDIS, "--no-auth-warning", "FLUSHALL");
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao limpar o Redis.", e);
        }
    }

    public static synchronized String kafka() {
        if (kafka == null) {
            // Kafka 3.9 refuses to format its storage when the controller would be advertised as 0.0.0.0, which is
            // what Testcontainers configures; the controller only talks inside the container, so it uses localhost.
            kafka = new KafkaContainer("apache/kafka:3.9.0")
                    .withEnv("KAFKA_LISTENERS", "PLAINTEXT://0.0.0.0:9092,BROKER://0.0.0.0:9093,CONTROLLER://localhost:9094");
            kafka.start();
            criarTopicos(kafka.getBootstrapServers());
        }
        return kafka.getBootstrapServers();
    }

    private static synchronized PostgreSQLContainer<?> postgres() {
        if (postgres == null) {
            postgres = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("trilha_admin")
                    .withUsername("trilha_admin")
                    .withPassword("trilha_admin")
                    .withEnv("TRILHA_DB_PASSWORD", SENHA_SERVICOS)
                    .withCopyFileToContainer(MountableFile.forClasspathResource("trilha-testes/postgres/" + SCRIPT_INICIAL),
                            "/docker-entrypoint-initdb.d/" + SCRIPT_INICIAL);
            postgres.start();
        }
        return postgres;
    }

    private static synchronized GenericContainer<?> conteinerRedis() {
        if (redis == null) {
            redis = new GenericContainer<>("redis:7.4-alpine")
                    .withCommand("redis-server", "--requirepass", SENHA_REDIS, "--appendonly", "no")
                    .withExposedPorts(PORTA_REDIS);
            redis.start();
        }
        return redis;
    }

    private static synchronized MongoDBContainer conteinerMongo() {
        if (mongo == null) {
            mongo = new MongoDBContainer("mongo:7.0");
            mongo.start();
        }
        return mongo;
    }

    /** The same topics as infra/kafka/criar-topicos.sh: 6 partitions per area, 1 per DLQ. */
    private static void criarTopicos(String endereco) {
        List<NewTopic> topicos = new ArrayList<>();
        for (String topico : TOPICOS) {
            topicos.add(new NewTopic(topico, PARTICOES, (short) 1));
            topicos.add(new NewTopic(topico + ".dlq", 1, (short) 1));
        }
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, endereco))) {
            admin.createTopics(topicos).all().get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Falha ao criar os tópicos.", e);
        }
    }
}
