package br.pucminas.plateia.gravador;

import br.pucminas.plateia.modelo.Bloco;
import br.pucminas.plateia.modelo.Entidade;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.modelo.TipoSetor;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Section 19.9: the data writer against the images of the Compose file, in Testcontainers. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "plateia.chave-produtora=chave-teste")
class GravadorTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("plateia")
            .withInitScript("db/01_banco.sql");

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.0")
            // On Docker Desktop for Windows the controller must listen on localhost only, or the broker exits.
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://0.0.0.0:9092,BROKER://0.0.0.0:9093,CONTROLLER://localhost:9094");

    static {
        POSTGRES.start();
        KAFKA.start();
        try (AdminClient admin = AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(new NewTopic(Mudanca.TOPICO, 12, (short) 1))).all().get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Instant AGORA = Instant.parse("2026-12-12T13:00:41.207Z");

    @Autowired
    AplicadorPorVersao aplicador;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TestRestTemplate http;

    @Test
    void t17_versaoTresAntesDaDoisDeixaOBancoComATres() {
        Lugar v1 = Lugar.disponivel("T17-C-1-1", "T17", "C-1", 1);
        Lugar v2 = v1.reservar("R-T17");
        Lugar v3 = v2.vender();

        aplicador.aplicar(Mudanca.de(v1, AGORA));
        aplicador.aplicar(Mudanca.de(v3, AGORA));
        aplicador.aplicar(Mudanca.de(v2, AGORA));

        assertThat(jdbc.queryForMap("SELECT estado, versao FROM lugar WHERE id = 'T17-C-1-1'"))
                .containsEntry("estado", "VENDIDO").containsEntry("versao", 3L);
    }

    @Test
    void t18_mesmaMudancaEntregueDuasVezesEAplicadaUmaVez() {
        Mudanca mudanca = Mudanca.de(Lugar.disponivel("T18-C-1-1", "T18", "C-1", 1), AGORA);

        assertThat(aplicador.aplicar(mudanca)).isTrue();
        assertThat(aplicador.aplicar(mudanca)).isFalse();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM mudanca_aplicada WHERE mudanca_id = ?", Long.class,
                mudanca.mudancaId())).isEqualTo(1);
    }

    @Test
    void consomeABombaEmLoteEAlimentaORelatorio() throws Exception {
        String showId = "kafka-" + UUID.randomUUID().toString().substring(0, 8);
        Show show = new Show(showId, "Turnê Horizonte", "Mineirão", AGORA, AGORA.plus(Duration.ofDays(30)), 10, 4,
                new BigDecimal("0.10"));
        Setor setor = new Setor("K" + showId.substring(6, 11).toUpperCase(), showId, "Cadeira Inferior",
                TipoSetor.NUMERADO, new BigDecimal("520.00"), 10, List.of(new Bloco("C", 1, 10)));
        Lugar lugar = Lugar.disponivel(setor.idLugar("C-1", 1), setor.setorId(), "C-1", 1).reservar("R-K1").vender();
        ItemReserva item = new ItemReserva(lugar.lugarId(), "a".repeat(64), "cifrado", TipoIngresso.MEIA,
                new BigDecimal("260.00"));
        Reserva paga = new Reserva("R-K1-" + showId.substring(6, 11), showId, setor.setorId(), List.of(item),
                new BigDecimal("260.00"), new BigDecimal("26.00"), new BigDecimal("286.00"), AGORA,
                AGORA.plus(Duration.ofMinutes(10)), EstadoReserva.PAGA, "PAG-" + showId, List.of("I-" + showId), 3);
        Ingresso ingresso = new Ingresso("I-" + showId.substring(6), paga.reservaId(), showId, setor.setorId(),
                lugar.lugarId(), TipoIngresso.MEIA, item.hashCpf(), "cifrado", "qr", false, null, 1);
        Ingresso duplicado = new Ingresso("I2-" + showId.substring(6), paga.reservaId(), showId, setor.setorId(),
                lugar.lugarId(), TipoIngresso.MEIA, item.hashCpf(), "cifrado", "qr", false, null, 1);

        enviar(List.of(Mudanca.de(Entidade.SHOW, showId, 1, show, AGORA),
                Mudanca.de(Entidade.SETOR, setor.setorId(), 1, setor, AGORA),
                Mudanca.de(lugar, AGORA), Mudanca.de(paga, AGORA), Mudanca.de(ingresso, AGORA),
                Mudanca.de(duplicado, AGORA)));

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM ingresso WHERE show_id = ?", Long.class, showId)).isEqualTo(1));
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.set("X-Chave-Produtora", "chave-teste");
        ResponseEntity<RelatorioController.Relatorio> resposta = http.exchange("/api/v1/shows/" + showId + "/relatorio",
                HttpMethod.GET, new HttpEntity<>(cabecalhos), RelatorioController.Relatorio.class);

        assertThat(resposta.getBody().show()).isEqualTo("Turnê Horizonte");
        assertThat(resposta.getBody().dadosAte()).isNotNull();
        assertThat(resposta.getBody().setores()).containsExactly(
                new RelatorioController.LinhaSetor("Cadeira Inferior", 1, 0));
        assertThat(jdbc.queryForObject("SELECT blocos::text FROM setor WHERE id = ?", String.class, setor.setorId()))
                .contains("lugaresPorFila");
    }

    @Test
    void relatorioExigeAChaveDaProdutora() {
        assertThat(http.getForEntity("/api/v1/shows/qualquer/relatorio", String.class).getStatusCode().value())
                .isEqualTo(401);
    }

    private static void enviar(List<Mudanca> mudancas) throws Exception {
        try (KafkaProducer<String, String> produtor = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class))) {
            for (Mudanca mudanca : mudancas) {
                produtor.send(new ProducerRecord<>(Mudanca.TOPICO, mudanca.id(), mudanca.paraJson())).get();
            }
        }
    }
}
