package br.pucminas.trilha.busca.api;

import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.ProdutorDeTeste;
import br.pucminas.trilha.testes.SegurancaDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** CQRS of section 9.2 and the plan B of section 9.5, against real OpenSearch and Kafka. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SegurancaDeTeste.class)
class BuscaTest {

    private static final HttpServer CATALOGO = catalogoFalso();

    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.kafka(registro);
        String opensearch = InfraTrilha.opensearch();
        registro.add("trilha.opensearch.url", () -> opensearch);
        registro.add("trilha.opensearch.indice", () -> "cursos-" + UUID.randomUUID());
        registro.add("trilha.catalogo.url", () -> "http://localhost:" + CATALOGO.getAddress().getPort());
    }

    @AfterAll
    static void parar() {
        CATALOGO.stop(0);
    }

    @Test
    void indiceMontadoPorEventosET18PlanoBComOOpenSearchParado() {
        String docker = "docker-" + UUID.randomUUID().toString().substring(0, 6);
        String kube = "kube-" + UUID.randomUUID().toString().substring(0, 6);
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new CursoPublicado(docker, 1, "Docker do zero", "Contêineres e imagens", "devops",
                    "INICIANTE", new BigDecimal("197.00"), 33600));
            produtor.publicar(new CursoPublicado(kube, 1, "Kubernetes com Docker", "Pods e deployments", "devops",
                    "INTERMEDIARIO", new BigDecimal("149.90"), 7200));
            produtor.publicar(new NotaDoCursoAtualizada(kube, new BigDecimal("4.8"), 12, false));
            produtor.publicar(new NotaDoCursoAtualizada(docker, new BigDecimal("4.6"), 12, false));
            produtor.publicar(new CursoAtualizado(docker, 2, "Docker do zero", "Contêineres, imagens e Compose",
                    "devops", "INICIANTE", new BigDecimal("197.00"), 33600));
            // Older version arriving late: must not undo version 2.
            produtor.publicar(new CursoPublicado(docker, 1, "Título antigo", "x", "devops", "INICIANTE",
                    new BigDecimal("10.00"), 33600));
        }
        await().atMost(Duration.ofSeconds(60)).untilAsserted(() -> {
            JsonNode resultado = buscar("q=docker&ordem=nota");
            assertThat(resultado.get("fonte").asText()).isEqualTo("INDICE");
            assertThat(resultado.get("cursos")).hasSize(2);
            assertThat(resultado.get("cursos").get(0).get("cursoId").asText()).isEqualTo(kube);
            assertThat(resultado.get("cursos").get(1).get("nota").decimalValue()).isEqualByComparingTo("4.6");
            assertThat(resultado.get("cursos").get(1).get("titulo").asText()).isEqualTo("Docker do zero");
            assertThat(resultado.get("cursos").get(1).get("duracaoHoras").asInt()).isEqualTo(10);
        });
        assertThat(buscar("q=docker&nivel=intermediario").get("cursos")).hasSize(1);

        InfraTrilha.pausar(InfraTrilha.conteinerOpensearch());
        try {
            JsonNode planoB = buscar("q=docker");
            assertThat(planoB.get("fonte").asText()).isEqualTo("DESTAQUES");
            assertThat(planoB.get("aviso").asText()).contains("destaque");
            assertThat(planoB.get("cursos").get(0).get("cursoId").asText()).isEqualTo("docker-do-zero");
            assertThat(planoB.get("cursos").get(0).get("novo").asBoolean()).isTrue();
        } finally {
            InfraTrilha.retomar(InfraTrilha.conteinerOpensearch());
        }
    }

    private JsonNode buscar(String consulta) {
        return http.getForObject("/api/v1/busca?" + consulta, JsonNode.class);
    }

    private static HttpServer catalogoFalso() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/api/v1/cursos/destaques", troca -> {
                byte[] corpo = """
                        [{"cursoId":"docker-do-zero","titulo":"Docker do zero","descricao":"Contêineres",
                          "categoria":"devops","nivel":"INICIANTE","precoAvulso":197.00,"duracaoHoras":10}]"""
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

    record CursoPublicado(String cursoId, int versao, String titulo, String descricao, String categoria, String nivel,
                          BigDecimal precoAvulso, int duracaoTotalSegundos) implements Evento {
        public String topico() {
            return "catalogo";
        }

        public String chave() {
            return cursoId;
        }
    }

    record CursoAtualizado(String cursoId, int versao, String titulo, String descricao, String categoria, String nivel,
                           BigDecimal precoAvulso, int duracaoTotalSegundos) implements Evento {
        public String topico() {
            return "catalogo";
        }

        public String chave() {
            return cursoId;
        }
    }

    record NotaDoCursoAtualizada(String cursoId, BigDecimal nota, int totalAvaliacoes, boolean novo)
            implements Evento {
        public String topico() {
            return "avaliacoes";
        }

        public String chave() {
            return cursoId;
        }
    }
}
