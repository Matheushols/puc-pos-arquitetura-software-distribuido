package br.pucminas.largada.fotos;

import br.pucminas.largada.plataforma.teste.BrokerSimulado;
import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** The whole way of a photo except the function: signed address, direct upload, event, search, removal. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FotosIT {

    static final GenericContainer<?> SEAWEEDFS = new GenericContainer<>("chrislusf/seaweedfs:3.80")
            .withCommand("server", "-s3", "-dir=/data", "-master.volumeSizeLimitMB=64")
            .withExposedPorts(8333).waitingFor(Wait.forListeningPorts(8333).withStartupTimeout(Duration.ofMinutes(2)));
    static final BrokerSimulado BROKER = new BrokerSimulado();

    static {
        SEAWEEDFS.start();
    }

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
        String s3 = "http://" + SEAWEEDFS.getHost() + ":" + SEAWEEDFS.getMappedPort(8333);
        registro.add("largada.s3.url", () -> s3);
        registro.add("largada.s3.url-publica", () -> s3);
        registro.add("largada.s3.chave", () -> "qualquer");
        registro.add("largada.s3.segredo", () -> "qualquer");
        registro.add("largada.broker-url", BROKER::url);
    }

    @AfterAll
    static void parar() {
        BROKER.close();
    }

    @LocalServerPort
    int porta;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void foto_enviada_direto_ao_armazenamento_vira_evento_e_aparece_na_busca_pelo_numero() throws Exception {
        UUID prova = UUID.randomUUID();
        JsonNode lote = api().post().uri("/api/fotos/lotes").header("X-Chave", "chave-fotografo")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("provaId", prova, "quantidade", 3)).retrieve().body(JsonNode.class);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            JsonNode foto = lote.get(i);
            assertThat(enviar(foto.path("url").asText(), new byte[]{(byte) 0xFF, (byte) 0xD8, 1, 2, 3})).isEqualTo(200);
            ids.add(foto.path("id").asText());
        }
        ids.add(lote.get(2).path("id").asText());

        JsonNode confirmadas = api().post().uri("/api/fotos/confirmacoes").header("X-Chave", "chave-fotografo")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("ids", ids)).retrieve().body(JsonNode.class);

        assertThat(confirmadas.path("recebidas").asInt()).as("the third was never uploaded").isEqualTo(2);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(BROKER.recebidos("br.largada.foto.recebida")
                .stream().filter(e -> e.corpo().contains(prova.toString()))).hasSize(2));

        // What the function does after reading the bibs.
        jdbc.update("INSERT INTO foto_numero (foto_id, numero_peito, confianca) VALUES (?::uuid, 1234, 0.9)", ids.getFirst());
        jdbc.update("UPDATE foto SET status = 'PROCESSADA', processada_em = now() WHERE id = ?::uuid", ids.getFirst());

        JsonNode encontradas = api().get().uri("/api/fotos?provaId={p}&numero=1234", prova).retrieve().body(JsonNode.class);
        assertThat(encontradas).hasSize(1);
        assertThat(baixar(encontradas.get(0).path("url").asText())).isEqualTo(200);

        var removida = api().delete().uri("/api/fotos/{id}", ids.getFirst()).header("X-Chave", "chave-organizador")
                .retrieve().toBodilessEntity();
        assertThat(removida.getStatusCode().value()).isEqualTo(204);
        assertThat(api().get().uri("/api/fotos?provaId={p}&numero=1234", prova).retrieve().body(JsonNode.class)).isEmpty();
        assertThat(baixar(encontradas.get(0).path("url").asText())).isEqualTo(404);
    }

    @Test
    void evento_que_esgotou_as_tentativas_deixa_a_foto_para_revisao() {
        UUID prova = UUID.randomUUID();
        String id = api().post().uri("/api/fotos/lotes").header("X-Chave", "chave-fotografo")
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("provaId", prova, "quantidade", 1)).retrieve()
                .body(JsonNode.class).get(0).path("id").asText();
        jdbc.update("UPDATE foto SET status = 'RECEBIDA', recebida_em = now(), evento_em = now() WHERE id = ?::uuid", id);

        api().post().uri("/interno/fotos/falhas").header("ce-id", "foto-" + id).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fotoId", id, "provaId", prova, "chave", "x")).retrieve().toBodilessEntity();

        assertThat(jdbc.queryForObject("SELECT status FROM foto WHERE id = ?::uuid", String.class, id)).isEqualTo("PENDENTE_REVISAO");
    }

    private int enviar(String url, byte[] corpo) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "image/jpeg")
                .PUT(HttpRequest.BodyPublishers.ofByteArray(corpo)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private int baixar(String url) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private RestClient api() {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build();
    }
}
