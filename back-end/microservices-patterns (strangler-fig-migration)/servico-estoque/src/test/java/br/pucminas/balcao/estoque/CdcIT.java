package br.pucminas.balcao.estoque;

import br.pucminas.balcao.estoque.comandos.Reservas;
import br.pucminas.balcao.estoque.consulta.DiretorioDeLojas;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Sections 7.3 and 11.5 with the real pieces: the initialization scripts of both databases, Debezium and the
 * connector files of the Compose, from the WAL to the answer of the API.
 */
@SpringBootTest(properties = {"spring.kafka.listener.auto-startup=true", "balcao.lojas-url=http://localhost:1",
                              "balcao.monolito-url=http://localhost:1"})
class CdcIT extends Infra {

    private static final String ARTERIS = "7891000100103";
    private static final String SENHA = "teste";
    private static final Network REDE = Network.newNetwork();
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
    private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.0")
            // On Docker Desktop for Windows the controller must listen on localhost only, or the broker exits.
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://0.0.0.0:9092,BROKER://0.0.0.0:9093,CONTROLLER://localhost:9094")
            .withNetwork(REDE).withNetworkAliases("kafka");
    private static final PostgreSQLContainer<?> LEGADO = new PostgreSQLContainer<>("postgres:16-alpine")
            .withCommand("postgres", "-c", "wal_level=logical").withNetwork(REDE).withNetworkAliases("legado-db")
            .withDatabaseName("balcao_legado").withEnv("DEBEZIUM_DB_PASSWORD", SENHA)
            .withCopyFileToContainer(MountableFile.forHostPath(RAIZ.resolve("docker/db/legado")), "/docker-entrypoint-initdb.d");
    private static final GenericContainer<?> CONNECT = new GenericContainer<>("quay.io/debezium/connect:3.0")
            .withNetwork(REDE).withExposedPorts(8083)
            .withEnv(Map.of("BOOTSTRAP_SERVERS", "kafka:9093", "GROUP_ID", "teste",
                    "CONFIG_STORAGE_TOPIC", "_configs", "OFFSET_STORAGE_TOPIC", "_offsets", "STATUS_STORAGE_TOPIC", "_status",
                    "CONNECT_CONFIG_PROVIDERS", "env",
                    "CONNECT_CONFIG_PROVIDERS_ENV_CLASS", "org.apache.kafka.common.config.provider.EnvVarConfigProvider",
                    "DEBEZIUM_DB_PASSWORD", SENHA))
            .waitingFor(Wait.forHttp("/connectors").forPort(8083).withStartupTimeout(Duration.ofMinutes(3)));

    @Autowired
    DiretorioDeLojas lojas;
    @Autowired
    Reservas reservas;
    @Autowired
    TransactionTemplate transacao;
    @Autowired
    ConsumerFactory<String, String> consumidores;

    /** The topics exist before the listeners start, as in the Compose file. */
    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) throws Exception {
        REDIS.start();
        KAFKA.start();
        LEGADO.start();
        try (Admin admin = Admin.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of("balcao.pedidos", "balcao.pagamentos", "balcao.lojas", "balcao.estoque",
                    "legado.public.produto", "legado.public.preco", "legado.public.estoque_loja",
                    "__debezium-heartbeat.legado", "__debezium-heartbeat.outbox-estoque").stream()
                    .map(topico -> new NewTopic(topico, 1, (short) 1)).toList()).all().get();
        }
        registro.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registro.add("spring.data.redis.host", REDIS::getHost);
        registro.add("spring.data.redis.port", REDIS::getFirstMappedPort);
    }

    /** The context is up by now, so the migrations have created the outbox and its publication. */
    @BeforeAll
    static void conectores(@Autowired DiretorioDeLojas contextoNoAr) throws Exception {
        CONNECT.start();
        registrar("legado", null);
        // The database of the services is shared by the tests of this module and has no alias in this network.
        String endereco = BANCO.getContainerInfo().getNetworkSettings().getNetworks().values().iterator().next().getIpAddress();
        DockerClientFactory.instance().client().connectToNetworkCmd()
                .withNetworkId("bridge").withContainerId(CONNECT.getContainerId()).exec();
        registrar("outbox-estoque", endereco);
    }

    private static void registrar(String conector, String enderecoDoBanco) throws Exception {
        String config = Files.readString(RAIZ.resolve("docker/debezium/conectores/" + conector + ".json"));
        if (enderecoDoBanco != null) {
            config = config.replace("\"servicos-db\"", "\"" + enderecoDoBanco + "\"");
        }
        RestClient connect = RestClient.create("http://" + CONNECT.getHost() + ":" + CONNECT.getMappedPort(8083));
        connect.put().uri("/connectors/{nome}/config", conector).contentType(MediaType.APPLICATION_JSON).body(config)
                .retrieve().toBodilessEntity();
    }

    @Test
    void vendaNoCaixaChegaAoDisponivelEmMenosDe2Segundos() throws Exception {
        lojas.gravar(List.of(new DiretorioDeLojas.Loja(12, "Balcão Aldeota", -3.739074, -38.491349)));
        await().atMost(Duration.ofSeconds(90)).untilAsserted(() -> assertThat(disponibilidade()).contains("\"disponivel\":6"));

        executarNoLegado("UPDATE estoque_loja SET qt_atual = qt_atual - 2 WHERE cd_loja = 12 AND cd_ean = '" + ARTERIS + "'");
        await().atMost(Duration.ofSeconds(2)).pollInterval(Duration.ofMillis(50))
                .untilAsserted(() -> assertThat(disponibilidade()).contains("\"disponivel\":4"));
    }

    @Test
    void outboxViraMensagemComChaveDoPedidoERastro() {
        UUID pedido = UUID.randomUUID();
        transacao.executeWithoutResult(status -> reservas.reservar(pedido, 99, List.of(new Reservas.Item("1", 1))));
        try (Consumer<String, String> leitor = consumidores.createConsumer("teste-outbox", "")) {
            leitor.subscribe(List.of("balcao.estoque"));
            ConsumerRecord<String, String> mensagem = await().atMost(Duration.ofSeconds(90)).until(() -> {
                for (ConsumerRecord<String, String> lida : leitor.poll(Duration.ofMillis(500))) {
                    if (pedido.toString().equals(lida.key())) {
                        return lida;
                    }
                }
                return null;
            }, lida -> lida != null);
            assertThat(mensagem.value()).startsWith("{").contains("EstoqueIndisponivel", "specversion");
            assertThat(new String(mensagem.headers().lastHeader("tipo").value())).isEqualTo("EstoqueIndisponivel");
            assertThat(mensagem.headers().lastHeader("traceparent")).isNotNull();
        }
    }

    private String disponibilidade() throws Exception {
        return http.perform(get("/api/disponibilidade/" + ARTERIS).param("lojaId", "12"))
                .andReturn().getResponse().getContentAsString();
    }

    private static void executarNoLegado(String sql) throws Exception {
        try (Connection conexao = DriverManager.getConnection(LEGADO.getJdbcUrl(), LEGADO.getUsername(), LEGADO.getPassword());
             Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }
}
