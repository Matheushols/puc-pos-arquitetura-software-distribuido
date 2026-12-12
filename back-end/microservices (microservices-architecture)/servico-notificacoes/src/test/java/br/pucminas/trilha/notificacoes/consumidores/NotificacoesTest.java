package br.pucminas.trilha.notificacoes.consumidores;

import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.ProdutorDeTeste;
import br.pucminas.trilha.testes.SegurancaDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RF14 end to end: event in Kafka, name and e-mail from a fake Keycloak, message in a real Mailpit. */
@SpringBootTest
@Import(SegurancaDeTeste.class)
class NotificacoesTest {

    private static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.21")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/livez").forPort(8025));
    private static final HttpServer KEYCLOAK = keycloakFalso();

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        MAILPIT.start();
        InfraTrilha.kafka(registro);
        registro.add("spring.mail.host", MAILPIT::getHost);
        registro.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
        registro.add("trilha.notificacoes.diretorio-url",
                () -> "http://localhost:" + KEYCLOAK.getAddress().getPort() + "/admin/realms/trilha");
    }

    @AfterAll
    static void parar() {
        KEYCLOAK.stop(0);
        MAILPIT.stop();
    }

    @Test
    void certificadoEmitidoViraEmailParaOAluno() {
        String codigo = "TRL-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase() + "-9QXA";
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new CertificadoEmitido(UUID.randomUUID(), codigo, "beatriz-id", "docker-do-zero",
                    "Docker do zero"));
        }
        RestClient mailpit = RestClient.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025));
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            JsonNode caixa = new ObjectMapper().readTree(
                    mailpit.get().uri("/api/v1/search?query={q}", codigo).retrieve().body(String.class));
            assertThat(caixa.path("messages")).hasSize(1);
            JsonNode email = caixa.path("messages").get(0);
            assertThat(email.path("Subject").asText()).isEqualTo("Parabéns, seu certificado está pronto");
            assertThat(email.path("To").get(0).path("Address").asText()).isEqualTo("beatriz@trilha.local");
        });
    }

    private static HttpServer keycloakFalso() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/admin/realms/trilha/users/", troca -> {
                byte[] corpo = """
                        {"id":"beatriz-id","username":"beatriz","firstName":"Beatriz","email":"beatriz@trilha.local"}"""
                        .getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().set("Content-Type", "application/json");
                troca.sendResponseHeaders(200, corpo.length);
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(corpo);
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    record CertificadoEmitido(UUID certificadoId, String codigo, String alunoId, String cursoId, String tituloCurso)
            implements Evento {
        public String topico() {
            return "certificados";
        }

        public String chave() {
            return alunoId;
        }
    }
}
