package br.pucminas.lastro;

import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import br.pucminas.lastro.pipeline.filtros.Extratos;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The API through a real Tomcat and real HTTP, where MockMvc cannot reach: the multipart size limit,
 * the absolute Location, the Problem Details media type on the wire and two requests racing for one bill.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiHttpRealIntegracaoTest {

    private static final String PROBLEMA = "application/problem+json";
    private static final String FITID_L4 = "202611110001";
    private static final String FITID_L5 = "202611110002";

    @LocalServerPort
    int porta;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ContatoRepository contatos;
    @Autowired
    TituloRepository titulos;
    @Autowired
    RegraCategorizacaoRepository regras;
    @Autowired
    LancamentoRepository lancamentos;

    private final HttpClient http = HttpClient.newHttpClient();
    private CenarioSecao14 cenario;

    @BeforeEach
    void prepararOCenario() {
        BancoDeTeste.limpar(jdbc);
        cenario = new CenarioSecao14(contas, contatos, titulos, regras);
    }

    @Test
    void importaPorHttpEAcompanhaPeloLocationAteConcluir() throws Exception { // RF06, RF07, section 14.4
        HttpResponse<String> aceita = importar(Extratos.ler(Extratos.SECAO_14), "extrato.ofx");

        assertThat(aceita.statusCode()).isEqualTo(202);
        String local = aceita.headers().firstValue("Location").orElseThrow();
        assertThat(local).startsWith("http://localhost:" + porta + "/api/v1/importacoes/");
        assertThat((String) JsonPath.read(aceita.body(), "$.status")).isEqualTo("RECEBIDA");

        String concluida = aguardarConclusao(URI.create(local));
        assertThat((Integer) JsonPath.read(concluida, "$.resumo.lidos")).isEqualTo(8);
        assertThat((Integer) JsonPath.read(concluida, "$.resumo.quarentena")).isEqualTo(1);
        assertThat((Integer) JsonPath.read(concluida, "$.resumo.conciliadosAutomaticamente")).isEqualTo(4);
        assertThat((Integer) JsonPath.read(concluida, "$.resumo.sugestoes")).isEqualTo(1);
        assertThat((List<?>) JsonPath.read(concluida, "$.metricas")).hasSize(8);
    }

    @Test
    void arquivoAcimaDoLimiteDoMultipartResponde413EmProblemDetails() throws Exception { // RN01
        HttpResponse<String> resposta = importar(new byte[5 * 1024 * 1024 + 100 * 1024], "grande.ofx");

        assertThat(resposta.statusCode()).isEqualTo(413);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith(PROBLEMA));
        assertThat((String) JsonPath.read(resposta.body(), "$.title")).isEqualTo("Arquivo grande demais");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM importacao", Integer.class)).isZero();
    }

    @Test
    void errosChegamComoProblemDetailsSemDetalhesInternos() throws Exception { // section 15
        HttpResponse<String> naoEncontrada = enviar(HttpRequest.newBuilder(url("/api/v1/contas/999999")).GET());
        HttpResponse<String> corpoQuebrado = enviar(HttpRequest.newBuilder(url("/api/v1/contas"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{ não é json")));

        assertThat(naoEncontrada.statusCode()).isEqualTo(404);
        assertThat(naoEncontrada.headers().firstValue("Content-Type").orElseThrow()).startsWith(PROBLEMA);
        assertThat((String) JsonPath.read(naoEncontrada.body(), "$.instance")).isEqualTo("/api/v1/contas/999999");
        assertThat(corpoQuebrado.statusCode()).isEqualTo(400);
        assertThat(corpoQuebrado.body()).doesNotContain("Exception", "jackson", "at line");
    }

    @Test
    void doisLancamentosDisputandoOMesmoTituloAoMesmoTempoSoUmConcilia() throws Exception { // RN20, section 15
        aguardarConclusao(URI.create(importar(Extratos.ler(Extratos.SECAO_14), "extrato.ofx")
                .headers().firstValue("Location").orElseThrow()));
        Map<String, Long> porFitid = lancamentos.findAll().stream()
                .collect(Collectors.toMap(Lancamento::getFitid, Lancamento::getId));
        long l4 = porFitid.get(FITID_L4);
        long l5 = porFitid.get(FITID_L5);
        long r2 = cenario.r2.getId();
        // L4 had settled R2 automatically; undoing it leaves two 890,00 credits and R2 open again.
        assertThat(enviar(post("/api/v1/lancamentos/" + l4 + "/desfazer", "")).statusCode()).isEqualTo(200);

        List<Integer> codigos = aoMesmoTempo(
                () -> conciliar(l4, r2).statusCode(),
                () -> conciliar(l5, r2).statusCode());

        assertThat(codigos).containsExactlyInAnyOrder(200, 409);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lancamento WHERE titulo_id = ?", Integer.class, r2))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM titulo WHERE id = ?", String.class, r2))
                .isEqualTo("BAIXADO");
    }

    private HttpResponse<String> conciliar(long lancamentoId, long tituloId) throws IOException, InterruptedException {
        return enviar(post("/api/v1/lancamentos/" + lancamentoId + "/conciliar",
                "{\"tituloId\": %d}".formatted(tituloId)));
    }

    /** Starts both calls on a latch, so they reach the server together. */
    @SafeVarargs
    private static List<Integer> aoMesmoTempo(Callable<Integer>... chamadas) throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(chamadas.length)) {
            List<Future<Integer>> futuros = Arrays.stream(chamadas)
                    .map(chamada -> executor.submit(() -> {
                        largada.await();
                        return chamada.call();
                    }))
                    .toList();
            largada.countDown();
            List<Integer> codigos = new ArrayList<>();
            for (Future<Integer> futuro : futuros) {
                codigos.add(futuro.get());
            }
            return codigos;
        }
    }

    private String aguardarConclusao(URI importacao) throws IOException, InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            String corpo = enviar(HttpRequest.newBuilder(importacao).GET()).body();
            String status = JsonPath.read(corpo, "$.status");
            if (!status.equals("RECEBIDA") && !status.equals("PROCESSANDO")) {
                assertThat(status).isEqualTo("CONCLUIDA");
                return corpo;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("A importação não terminou em 10 s: " + importacao);
    }

    private HttpResponse<String> importar(byte[] arquivo, String nome) throws IOException, InterruptedException {
        String fronteira = UUID.randomUUID().toString();
        ByteArrayOutputStream corpo = new ByteArrayOutputStream();
        corpo.writeBytes(("--" + fronteira + "\r\nContent-Disposition: form-data; name=\"arquivo\"; filename=\""
                + nome + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corpo.writeBytes(arquivo);
        corpo.writeBytes(("\r\n--" + fronteira + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return enviar(HttpRequest.newBuilder(url("/api/v1/contas/" + cenario.conta.getId() + "/importacoes"))
                .header("Content-Type", "multipart/form-data; boundary=" + fronteira)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo.toByteArray())));
    }

    private HttpRequest.Builder post(String caminho, String json) {
        return HttpRequest.newBuilder(url(caminho)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
    }

    private HttpResponse<String> enviar(HttpRequest.Builder requisicao) throws IOException, InterruptedException {
        return http.send(requisicao.timeout(Duration.ofSeconds(10)).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private URI url(String caminho) {
        return URI.create("http://localhost:" + porta + caminho);
    }
}
