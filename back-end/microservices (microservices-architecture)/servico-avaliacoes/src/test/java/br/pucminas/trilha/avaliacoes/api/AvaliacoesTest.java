package br.pucminas.trilha.avaliacoes.api;

import br.pucminas.trilha.avaliacoes.eventos.NotaDoCursoAtualizada;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.testes.EventosPublicados;
import br.pucminas.trilha.testes.InfraTrilha;
import br.pucminas.trilha.testes.ProdutorDeTeste;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RN13 and RN14 against real PostgreSQL and Kafka. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SegurancaDeTeste.class)
class AvaliacoesTest {

    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.postgresEKafka(registro, "trilha_avaliacoes", "svc_avaliacoes");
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
    void t12SemOs30PorCentoE422() {
        String curso = novoCurso();
        ResponseEntity<JsonNode> resposta = avaliar(TokensDeTeste.aluno(), curso, 5);
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(resposta.getHeaders().getContentType().toString()).contains("problem+json");
    }

    @Test
    void t13ESegundaAvaliacaoAtualizaAPrimeira() {
        String curso = novoCurso();
        String aluno = UUID.randomUUID().toString();
        elegivel(aluno, curso);
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        String primeira = avaliar(token, curso, 3).getBody().get("id").asText();
        String segunda = avaliar(token, curso, 5).getBody().get("id").asText();
        assertThat(segunda).isEqualTo(primeira);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM avaliacao WHERE curso_id = ?", Integer.class, curso))
                .isEqualTo(1);
        assertThat(publico(curso).get("recentes").get(0).get("nota").asInt()).isEqualTo(5);
    }

    @Test
    void t14QuatroAvaliacoesENovoECincoTemNota() {
        String curso = novoCurso();
        int[] notas = {5, 4, 5, 4, 5};
        for (int i = 0; i < 4; i++) {
            avaliarComoNovoAluno(curso, notas[i]);
        }
        JsonNode quatro = publico(curso);
        assertThat(quatro.get("novo").asBoolean()).isTrue();
        assertThat(quatro.get("nota").isNull()).isTrue();
        assertThat(publicados.aguardar(NotaDoCursoAtualizada.class,
                e -> e.cursoId().equals(curso) && e.totalAvaliacoes() == 4).nota()).isNull();

        avaliarComoNovoAluno(curso, notas[4]);
        NotaDoCursoAtualizada cinco = publicados.aguardar(NotaDoCursoAtualizada.class,
                e -> e.cursoId().equals(curso) && e.totalAvaliacoes() == 5);
        assertThat(cinco.novo()).isFalse();
        assertThat(cinco.nota()).isEqualByComparingTo("4.6");
    }

    @Test
    void escreverExigeTokenELerEPublico() {
        String curso = novoCurso();
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        assertThat(http.exchange("/api/v1/cursos/" + curso + "/avaliacao", HttpMethod.PUT,
                new HttpEntity<>(Map.of("nota", 5), cabecalhos), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(http.getForEntity("/api/v1/avaliacoes/cursos/" + curso, String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    private void avaliarComoNovoAluno(String curso, int nota) {
        String aluno = UUID.randomUUID().toString();
        elegivel(aluno, curso);
        assertThat(avaliar(TokensDeTeste.aluno(aluno, "Aluno"), curso, nota).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private void elegivel(String aluno, String curso) {
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new ProgressoMarcado(UUID.randomUUID(), aluno, curso, 31.5));
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM elegivel WHERE aluno_id = ? AND curso_id = ?", Integer.class, aluno, curso) == 1);
    }

    private ResponseEntity<JsonNode> avaliar(String token, String curso, int nota) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(token);
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange("/api/v1/cursos/" + curso + "/avaliacao", HttpMethod.PUT,
                new HttpEntity<>(Map.of("nota", nota, "comentario", "Comentário"), cabecalhos), JsonNode.class);
    }

    private JsonNode publico(String curso) {
        return http.getForObject("/api/v1/avaliacoes/cursos/" + curso, JsonNode.class);
    }

    private static String novoCurso() {
        return "curso-" + UUID.randomUUID().toString().substring(0, 8);
    }

    record ProgressoMarcado(UUID matriculaId, String alunoId, String cursoId, double percentual) implements Evento {
        @Override
        public String topico() {
            return "aprendizado";
        }

        @Override
        public String chave() {
            return alunoId;
        }
    }
}
