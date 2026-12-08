package br.pucminas.pulso.catraca;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/** RN13 and RN14 against a fake Acesso service that can be made slow. */
class CatracaTest {

    /** Thursday, 10/12/2026, 7h in Belo Horizonte. */
    private static final Instant QUINTA_7H = Instant.parse("2026-12-10T10:00:00Z");
    private static final String LISTA = """
            {"catraca":"SAV-01","unidadeId":1,"geradaEm":"2026-12-10T09:55:00Z","atualizarEmSegundos":300,
             "alunos":[{"alunoId":1,"carteirinha":"0000000001","primeiroNome":"Marina","faixaHorario":"LIVRE"}]}""";
    private static final String LIBERADA = """
            {"liberar":true,"motivo":null,"mensagemVisor":"Bom treino, Marina!","aluno":{"id":1,"primeiroNome":"Marina"},"modo":"ONLINE"}""";

    private HttpServer acesso;
    private volatile long atrasoMs;
    private final List<String> passagensRecebidas = new CopyOnWriteArrayList<>();
    private Catraca catraca;

    @BeforeEach
    void iniciar() throws IOException {
        acesso = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        acesso.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        acesso.createContext("/api/v1/acesso/verificacoes", troca -> responder(troca, 200, LIBERADA, atrasoMs));
        acesso.createContext("/api/v1/acesso/catracas/SAV-01/lista-local", troca -> responder(troca, 200, LISTA, 0));
        acesso.createContext("/api/v1/acesso/catracas/SAV-01/passagens-offline", troca -> {
            passagensRecebidas.add(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            responder(troca, 202, "", 0);
        });
        acesso.start();
        catraca = new Catraca("SAV-01",
                new ClienteAcesso(URI.create("http://localhost:" + acesso.getAddress().getPort()), "chave", "SAV-01"),
                Clock.fixed(QUINTA_7H, ZoneId.of("America/Sao_Paulo")));
        catraca.sincronizar();
    }

    @AfterEach
    void parar() {
        acesso.stop(0);
    }

    @Test
    @DisplayName("Com o Acesso respondendo, a decisão é online e nada fica guardado")
    void online() {
        Decisao decisao = catraca.passar("0000000001");

        assertThat(decisao).isEqualTo(new Decisao(true, null, "Bom treino, Marina!", Modo.ONLINE));
        assertThat(catraca.passagensGuardadas()).isEmpty();
    }

    @Test
    @DisplayName("T30: Acesso sem resposta por 1 s: a catraca decide pela lista local e envia a passagem depois")
    void t30SemRespostaEmUmSegundo() {
        atrasoMs = 1_500;

        long antes = System.nanoTime();
        Decisao decisao = catraca.passar("0000000001");
        long esperouMs = (System.nanoTime() - antes) / 1_000_000;

        assertThat(decisao).isEqualTo(new Decisao(true, null, "Bom treino, Marina!", Modo.LISTA_LOCAL));
        assertThat(esperouMs).isLessThan(1_400);
        assertThat(catraca.passagensGuardadas()).hasSize(1);

        atrasoMs = 0;
        catraca.sincronizar();

        assertThat(catraca.passagensGuardadas()).isEmpty();
        assertThat(passagensRecebidas).singleElement().satisfies(corpo -> assertThat(corpo)
                .contains("\"carteirinha\":\"0000000001\"", "\"ocorridaEm\":\"2026-12-10T10:00:00Z\"", "\"liberada\":true"));
    }

    @Test
    @DisplayName("Sem conexão, carteirinha fora da lista é negada e também guardada")
    void foraDaListaNegada() {
        acesso.stop(0);

        Decisao decisao = catraca.passar("9999999999");

        assertThat(decisao.liberar()).isFalse();
        assertThat(decisao.motivo()).isEqualTo("CARTEIRINHA_DESCONHECIDA");
        assertThat(catraca.passagensGuardadas()).singleElement()
                .extracting(PassagemGuardada::liberada).isEqualTo(false);
    }

    @Test
    @DisplayName("Sem conexão, a passagem guardada continua guardada até o Acesso voltar")
    void guardaAteVoltar() {
        acesso.stop(0);
        catraca.passar("0000000001");

        catraca.sincronizar();

        assertThat(catraca.passagensGuardadas()).hasSize(1);
        assertThat(catraca.listaLocal().alunos()).hasSize(1);
    }

    @Test
    @DisplayName("Offline também vale a antipassagem dupla de 2 minutos")
    void passagemDuplaOffline() {
        acesso.stop(0);

        assertThat(catraca.passar("0000000001").liberar()).isTrue();
        assertThat(catraca.passar("0000000001").motivo()).isEqualTo("PASSAGEM_DUPLA");
    }

    private static void responder(HttpExchange troca, int status, String corpo, long atrasoMs) throws IOException {
        try {
            Thread.sleep(atrasoMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", "application/json");
        try {
            troca.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(bytes);
                }
            }
        } catch (IOException e) {
            // The turnstile gave up waiting and closed the connection: expected in T30.
        } finally {
            troca.close();
        }
    }
}
