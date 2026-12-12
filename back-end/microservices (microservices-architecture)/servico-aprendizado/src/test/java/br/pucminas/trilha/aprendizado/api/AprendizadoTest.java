package br.pucminas.trilha.aprendizado.api;

import br.pucminas.trilha.aprendizado.eventos.AcessoRevogado;
import br.pucminas.trilha.aprendizado.eventos.CursoConcluido;
import br.pucminas.trilha.aprendizado.eventos.MinutosAssistidosDoDia;
import br.pucminas.trilha.aprendizado.eventos.ProgressoMarcado;
import br.pucminas.trilha.aprendizado.progresso.ConsolidacaoDiaria;
import br.pucminas.trilha.aprendizado.progresso.GravacaoPeriodica;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** RF07 to RF09 against real PostgreSQL, Redis and Kafka, with a fake Assinaturas for section 9.5. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "trilha.aprendizado.consolidacao-cron=-",
        "trilha.assinaturas.disjuntor-aberto=1s"})
@Import(SegurancaDeTeste.class)
class AprendizadoTest {

    private static final AssinaturasFalsas ASSINATURAS = new AssinaturasFalsas();
    private static EventosPublicados publicados;

    @Autowired
    TestRestTemplate http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    GravacaoPeriodica gravacao;
    @Autowired
    ConsolidacaoDiaria consolidacao;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry registro) {
        InfraTrilha.postgresEKafka(registro, "trilha_aprendizado", "svc_aprendizado");
        InfraTrilha.redis(registro);
        registro.add("trilha.assinaturas.url", ASSINATURAS::url);
    }

    @BeforeAll
    static void observar() {
        publicados = EventosPublicados.observar();
    }

    @AfterAll
    static void encerrar() throws InterruptedException {
        publicados.close();
        ASSINATURAS.close();
    }

    @Test
    void t16MatriculaLogoDepoisDaCompraPelaChamadaSincrona() {
        String curso = cursoPublicado(List.of(600));
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        assertThat(matricular(token, curso).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ASSINATURAS.darAcesso(aluno);
        ResponseEntity<JsonNode> matricula = matricular(token, curso);
        assertThat(matricula.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(matricula.getBody().get("origem").asText()).isEqualTo("COMPRA");
        assertThat(matricular(token, curso).getBody().get("id")).as("pedir de novo devolve a mesma")
                .isEqualTo(matricula.getBody().get("id"));
    }

    @Test
    void t17AssinaturasForaDoArEEventoAindaNaoChegouE503() {
        String curso = cursoPublicado(List.of(600));
        ASSINATURAS.ficarLento(true);
        try {
            ResponseEntity<JsonNode> resposta = matricular(TokensDeTeste.aluno(), curso);
            assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(resposta.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotBlank();
        } finally {
            ASSINATURAS.ficarLento(false);
        }
    }

    @Test
    void concluiOCursoComONomeDoAlunoEPreservaTudoSeORedisForApagado() {
        String curso = cursoPublicado(List.of(840, 100, 100));
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Beatriz Souza");
        conceder(aluno, curso);
        String matricula = matricular(token, curso).getBody().get("id").asText();

        assertThat(progresso(token, matricula, curso + "-1", 755).get("concluida").asBoolean()).isFalse();
        assertThat(progresso(token, matricula, curso + "-1", 756).get("concluida").asBoolean()).isTrue();
        ProgressoMarcado marcado = publicados.aguardar(ProgressoMarcado.class, e -> e.alunoId().equals(aluno));
        assertThat(marcado.percentual()).isGreaterThanOrEqualTo(30);
        progresso(token, matricula, curso + "-2", 95);
        progresso(token, matricula, curso + "-3", 40);

        // T19: Redis wiped after the periodic flush; the position and the conclusion come back from PostgreSQL.
        gravacao.gravar();
        InfraTrilha.limparRedis();
        JsonNode continuar = continuar(token, matricula);
        assertThat(continuar.get("aulaId").asText()).isEqualTo(curso + "-3");
        assertThat(continuar.get("posicaoSegundos").asInt()).isEqualTo(40);
        assertThat(continuar.get("aulas").get(0).get("concluida").asBoolean()).isTrue();

        progresso(token, matricula, curso + "-3", 90);
        CursoConcluido concluido = publicados.aguardar(CursoConcluido.class, e -> e.alunoId().equals(aluno));
        assertThat(concluido.nomeAluno()).isEqualTo("Beatriz Souza");
        assertThat(concluido.duracaoTotalSegundos()).isEqualTo(1040);
        assertThat(concluido.instrutorNome()).isEqualTo("Paulo Mendes");
        assertThat(publicados.todos(ProgressoMarcado.class, e -> e.alunoId().equals(aluno))).hasSize(1);

        InfraTrilha.limparRedis();
        assertThat(continuar(token, matricula).get("status").asText()).isEqualTo("CONCLUIDA");
    }

    @Test
    void t05AMesmaAulaTresVezesNoMesContaUmaVezNosMinutosDoDia() {
        String curso = cursoPublicado(List.of(60));
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        conceder(aluno, curso);
        String matricula = matricular(token, curso).getBody().get("id").asText();
        for (int vez = 0; vez < 3; vez++) {
            for (int posicao = 0; posicao <= 60; posicao += 15) {
                progresso(token, matricula, curso + "-1", posicao);
            }
        }
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        jdbc.update("DELETE FROM dia_consolidado WHERE dia = ?", java.sql.Date.valueOf(hoje));
        consolidacao.consolidar(hoje);
        MinutosAssistidosDoDia minutos = publicados.aguardar(MinutosAssistidosDoDia.class,
                e -> e.alunoId().equals(aluno));
        assertThat(minutos.segundos()).isEqualTo(60);
        assertThat(minutos.origem()).isEqualTo("COMPRA");
        assertThat(consolidacao.consolidar(hoje)).as("o mesmo dia não é publicado duas vezes").isZero();
    }

    @Test
    void reembolsoRevogaAMatriculaEGuardaOProgresso() {
        String curso = cursoPublicado(List.of(600));
        String aluno = UUID.randomUUID().toString();
        String token = TokensDeTeste.aluno(aluno, "Aluno");
        UUID compra = conceder(aluno, curso);
        String matricula = matricular(token, curso).getBody().get("id").asText();
        progresso(token, matricula, curso + "-1", 15);

        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new Reembolsado(aluno, "COMPRA", compra, curso));
        }
        AcessoRevogado revogado = publicados.aguardar(AcessoRevogado.class, e -> e.alunoId().equals(aluno));
        assertThat(revogado.matriculaId().toString()).isEqualTo(matricula);
        assertThat(revogado.motivo()).isEqualTo("REEMBOLSO");
        assertThat(enviar(HttpMethod.PUT, "/api/v1/progresso", token,
                Map.of("matriculaId", matricula, "aulaId", curso + "-1", "posicaoSegundos", 30)).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        gravacao.gravar();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM progresso_aula WHERE matricula_id = ?::uuid",
                Integer.class, matricula)).isEqualTo(1);
    }

    @Test
    void matriculaDeOutroAlunoE403() {
        String curso = cursoPublicado(List.of(600));
        String aluno = UUID.randomUUID().toString();
        conceder(aluno, curso);
        String matricula = matricular(TokensDeTeste.aluno(aluno, "Aluno"), curso).getBody().get("id").asText();
        assertThat(http.exchange("/api/v1/matriculas/" + matricula + "/continuar", HttpMethod.GET,
                new HttpEntity<>(bearer(TokensDeTeste.beatriz())), JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    /** A course with lessons {id}-1, {id}-2..., published on the catalog topic as the Catalogo would. */
    private String cursoPublicado(List<Integer> duracoes) {
        String curso = "curso-" + UUID.randomUUID().toString().substring(0, 8);
        List<Aula> aulas = new java.util.ArrayList<>();
        for (int i = 0; i < duracoes.size(); i++) {
            aulas.add(new Aula(curso + "-" + (i + 1), 1, i + 1, "Aula " + (i + 1), duracoes.get(i)));
        }
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new CursoPublicado(curso, 1, "Curso", "Paulo Mendes", aulas));
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM aula WHERE curso_id = ?", Integer.class, curso) == duracoes.size());
        return curso;
    }

    private UUID conceder(String aluno, String curso) {
        UUID compra = UUID.randomUUID();
        try (ProdutorDeTeste produtor = new ProdutorDeTeste()) {
            produtor.publicar(new AcessoConcedido(aluno, "COMPRA", compra, curso));
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbc.queryForObject(
                "SELECT count(*) FROM acesso WHERE referencia_id = ?", Integer.class, compra) == 1);
        return compra;
    }

    private ResponseEntity<JsonNode> matricular(String token, String curso) {
        return enviar(HttpMethod.POST, "/api/v1/matriculas", token, Map.of("cursoId", curso));
    }

    private JsonNode progresso(String token, String matricula, String aula, int posicao) {
        ResponseEntity<JsonNode> resposta = enviar(HttpMethod.PUT, "/api/v1/progresso", token,
                Map.of("matriculaId", matricula, "aulaId", aula, "posicaoSegundos", posicao));
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resposta.getBody();
    }

    private JsonNode continuar(String token, String matricula) {
        return http.exchange("/api/v1/matriculas/" + matricula + "/continuar", HttpMethod.GET,
                new HttpEntity<>(bearer(token)), JsonNode.class).getBody();
    }

    private ResponseEntity<JsonNode> enviar(HttpMethod metodo, String caminho, String token, Object corpo) {
        HttpHeaders cabecalhos = bearer(token);
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(caminho, metodo, new HttpEntity<>(corpo, cabecalhos), JsonNode.class);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders cabecalhos = new HttpHeaders();
        cabecalhos.setBearerAuth(token);
        return cabecalhos;
    }

    record Aula(String aulaId, int modulo, int ordem, String titulo, int duracaoSegundos) {
    }

    record CursoPublicado(String cursoId, int versao, String titulo, String instrutorNome, List<Aula> aulas)
            implements Evento {
        @Override
        public String topico() {
            return "catalogo";
        }

        @Override
        public String chave() {
            return cursoId;
        }
    }

    record AcessoConcedido(String alunoId, String origem, UUID referenciaId, String cursoId) implements Evento {
        @Override
        public String topico() {
            return "assinaturas";
        }

        @Override
        public String chave() {
            return alunoId;
        }
    }

    record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId) implements Evento {
        @Override
        public String topico() {
            return "assinaturas";
        }

        @Override
        public String chave() {
            return alunoId;
        }
    }
}
