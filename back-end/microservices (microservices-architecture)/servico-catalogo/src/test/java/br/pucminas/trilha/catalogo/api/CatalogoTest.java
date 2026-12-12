package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.catalogo.eventos.CursoAtualizado;
import br.pucminas.trilha.catalogo.eventos.CursoDespublicado;
import br.pucminas.trilha.catalogo.eventos.CursoPublicado;
import br.pucminas.trilha.testes.EventosPublicados;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.SegurancaDeTeste;
import br.pucminas.trilha.testes.TokensDeTeste;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** RF01 and RF02 against real MongoDB and Kafka: the course goes from draft to the catalog topic. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SegurancaDeTeste.class)
class CatalogoTest {

    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.mongo(registro, "trilha_catalogo");
        InfraTrilha.kafka(registro);
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar();
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        publicados.close();
    }

    @Test
    void doRascunhoAoCatalogoComNovaVersaoEDespublicacao() {
        JsonNode criado = enviar(HttpMethod.POST, "/api/v1/cursos", TokensDeTeste.paulo(), curso("Kubernetes na prática"))
                .getBody();
        String id = criado.get("id").asText();
        assertThat(id).startsWith("kubernetes-na-pratica");
        assertThat(criado.get("status").asText()).isEqualTo("RASCUNHO");
        assertThat(ler("/api/v1/cursos/" + id, null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(enviar(HttpMethod.POST, "/api/v1/cursos/" + id + "/publicacao", TokensDeTeste.paulo(), null)
                .getBody().get("status").asText()).isEqualTo("EM_APROVACAO");
        assertThat(enviar(HttpMethod.POST, "/api/v1/cursos/" + id + "/aprovacao", TokensDeTeste.paulo(), null)
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        enviar(HttpMethod.POST, "/api/v1/cursos/" + id + "/aprovacao", TokensDeTeste.admin(), null);

        CursoPublicado publicado = publicados.aguardar(CursoPublicado.class, e -> e.cursoId().equals(id));
        assertThat(publicado.versao()).isEqualTo(1);
        assertThat(publicado.duracaoTotalSegundos()).isEqualTo(1500);
        assertThat(publicado.aulas()).extracting("aulaId").doesNotContainNull();
        assertThat(publicado.instrutorNome()).isEqualTo("Paulo Mendes");
        assertThat(ler("/api/v1/cursos/" + id, null).getStatusCode()).isEqualTo(HttpStatus.OK);

        String aulaExistente = publicado.aulas().getFirst().aulaId();
        Map<String, Object> novaVersao = curso("Kubernetes na prática", aulaExistente);
        assertThat(enviar(HttpMethod.PUT, "/api/v1/cursos/" + id, TokensDeTeste.paulo(), novaVersao)
                .getBody().get("versao").asInt()).isEqualTo(2);
        CursoAtualizado atualizado = publicados.aguardar(CursoAtualizado.class, e -> e.cursoId().equals(id));
        assertThat(atualizado.versao()).isEqualTo(2);
        assertThat(atualizado.aulas().getFirst().aulaId()).isEqualTo(aulaExistente);

        assertThat(ler("/api/v1/cursos/destaques", null).getBody().findValuesAsText("cursoId")).contains(id);

        enviar(HttpMethod.POST, "/api/v1/cursos/" + id + "/despublicacao", TokensDeTeste.admin(), null);
        assertThat(publicados.aguardar(CursoDespublicado.class, e -> e.cursoId().equals(id)).versao()).isEqualTo(2);
        assertThat(publicados.todos(CursoPublicado.class, e -> e.cursoId().equals(id))).hasSize(1);
    }

    @Test
    void outroInstrutorNaoEditaEAlunoNaoCria() {
        String id = enviar(HttpMethod.POST, "/api/v1/cursos", TokensDeTeste.paulo(), curso("Linux essencial"))
                .getBody().get("id").asText();

        assertThat(enviar(HttpMethod.PUT, "/api/v1/cursos/" + id, TokensDeTeste.instrutor("outro", "Outra Pessoa"),
                curso("Linux essencial")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(enviar(HttpMethod.POST, "/api/v1/cursos", TokensDeTeste.beatriz(), curso("Curso pirata"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(enviar(HttpMethod.POST, "/api/v1/cursos", null, curso("Sem token")).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void precoForaDaFaixaEhRegraVioladaEmProblemDetails() {
        Map<String, Object> barato = new java.util.HashMap<>(curso("Curso barato"));
        barato.put("precoAvulso", 9.90);

        ResponseEntity<JsonNode> resposta = enviar(HttpMethod.POST, "/api/v1/cursos", TokensDeTeste.paulo(), barato);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(resposta.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(resposta.getBody().get("detail").asText()).contains("RN04");
    }

    private static Map<String, Object> curso(String titulo, String... idsDeAula) {
        Map<String, Object> primeira = new java.util.HashMap<>(Map.of("titulo", "Introdução", "duracaoSegundos", 600,
                "videoId", "vid-1"));
        if (idsDeAula.length > 0) {
            primeira.put("id", idsDeAula[0]);
        }
        return Map.of("titulo", titulo, "descricao", "Do zero ao cluster", "categoria", "devops",
                "nivel", "INTERMEDIARIO", "precoAvulso", 149.90,
                "modulos", java.util.List.of(Map.of("titulo", "Base", "aulas", java.util.List.of(primeira,
                        Map.of("titulo", "Pods", "duracaoSegundos", 900, "videoId", "vid-2")))));
    }

    private ResponseEntity<JsonNode> enviar(HttpMethod metodo, String caminho, String token, Object corpo) {
        return http.exchange(caminho, metodo, new HttpEntity<>(corpo, cabecalhos(token)), JsonNode.class);
    }

    private ResponseEntity<JsonNode> ler(String caminho, String token) {
        return http.exchange(caminho, HttpMethod.GET, new HttpEntity<>(cabecalhos(token)), JsonNode.class);
    }

    private static HttpHeaders cabecalhos(String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            cabecalhos.setBearerAuth(token);
        }
        return cabecalhos;
    }
}
