package br.pucminas.martelo.teste;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.pucminas.martelo.seguranca.Identidade;
import br.pucminas.martelo.seguranca.Tiquetes;

/** A well-behaved app over a real WebSocket. Remembers everything it received. */
public final class ClienteDeTeste extends TextWebSocketHandler implements AutoCloseable {

    public static final String ORIGEM = "http://localhost:8080";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration ESPERA = Duration.ofSeconds(10);

    private final List<JsonNode> recebidas = new ArrayList<>();
    private final List<Long> atrasosMs = new ArrayList<>();
    private int lidas;
    private CloseStatus fechamento;
    private WebSocketSession sessao;

    public static ClienteDeTeste conectar(InstanciaDeTeste instancia, UUID usuario, String papel) {
        return comTiquete(instancia, tiquete(instancia, usuario, papel, Duration.ofMinutes(5)));
    }

    public static String tiquete(InstanciaDeTeste instancia, UUID usuario, String papel, Duration login) {
        return instancia.bean(Tiquetes.class)
                .emitir(new Identidade(usuario, Set.of(papel), Instant.now().plus(login)));
    }

    public static ClienteDeTeste comTiquete(InstanciaDeTeste instancia, String tiquete) {
        return abrir(instancia, tiquete, ORIGEM, "martelo.v1");
    }

    public static ClienteDeTeste abrir(InstanciaDeTeste instancia, String tiquete, String origem, String versao) {
        ClienteDeTeste cliente = new ClienteDeTeste();
        WebSocketHttpHeaders cabecalhos = new WebSocketHttpHeaders();
        cabecalhos.setOrigin(origem);
        cabecalhos.setSecWebSocketProtocol(versao);
        URI endereco = URI.create("ws://localhost:" + instancia.porta() + "/ws?ticket=" + tiquete);
        try {
            cliente.sessao = new StandardWebSocketClient().execute(cliente, cabecalhos, endereco)
                    .get(ESPERA.toSeconds(), TimeUnit.SECONDS);
            return cliente;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public ClienteDeTeste entrar(String leilao) {
        return entrar(leilao, Map.of());
    }

    public ClienteDeTeste entrar(String leilao, Map<Integer, Long> ultimaSequencia) {
        enviar(Map.of("tipo", "ENTRAR", "leilao", leilao, "dados", Map.of("ultimaSequencia", ultimaSequencia)));
        return this;
    }

    public void lancar(String leilao, int lote, String valor, String idCliente) {
        enviar(Map.of("tipo", "DAR_LANCE", "leilao", leilao, "lote", lote,
                "dados", Map.of("valor", valor, "idCliente", idCliente, "seqConhecida", 1)));
    }

    public void comandar(String tipo, String leilao, int lote) {
        enviar(Map.of("tipo", tipo, "leilao", leilao, "lote", lote));
    }

    public void enviar(Object mensagem) {
        try {
            enviarTexto(JSON.writeValueAsString(mensagem));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public void enviarTexto(String texto) {
        try {
            sessao.sendMessage(new TextMessage(texto));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    protected synchronized void handleTextMessage(WebSocketSession sessao, TextMessage mensagem) throws Exception {
        JsonNode recebida = JSON.readTree(mensagem.getPayload());
        recebidas.add(recebida);
        if (recebida.has("em")) {
            atrasosMs.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - recebida.path("em").asLong()));
        }
        notifyAll();
    }

    @Override
    public synchronized void afterConnectionClosed(WebSocketSession sessao, CloseStatus status) {
        fechamento = status;
        notifyAll();
    }

    /** The next message of this type after the last one read; what comes between them is skipped. */
    public JsonNode proxima(String tipo) {
        return proxima(tipo, mensagem -> true);
    }

    public JsonNode comSeq(long seq) {
        return proxima(null, mensagem -> mensagem.path("seq").asLong() == seq
                && !mensagem.path("tipo").asText().equals("ESTADO_LOTE"));
    }

    private synchronized JsonNode proxima(String tipo, Predicate<JsonNode> condicao) {
        long limite = System.nanoTime() + ESPERA.toNanos();
        while (true) {
            while (lidas < recebidas.size()) {
                JsonNode mensagem = recebidas.get(lidas++);
                if ((tipo == null || mensagem.path("tipo").asText().equals(tipo)) && condicao.test(mensagem)) {
                    return mensagem;
                }
            }
            esperar(limite, "esperava " + tipo + " e recebeu " + recebidas);
        }
    }

    public synchronized int fechamento() {
        long limite = System.nanoTime() + ESPERA.toNanos();
        while (fechamento == null) {
            esperar(limite, "a conexão continua aberta");
        }
        return fechamento.getCode();
    }

    private void esperar(long limite, String falha) {
        long faltaMs = TimeUnit.NANOSECONDS.toMillis(limite - System.nanoTime());
        if (faltaMs <= 0) {
            throw new AssertionError(falha);
        }
        try {
            wait(faltaMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    public synchronized List<JsonNode> recebidas() {
        return List.copyOf(recebidas);
    }

    public List<JsonNode> recebidas(String tipo) {
        return recebidas().stream().filter(mensagem -> mensagem.path("tipo").asText().equals(tipo)).toList();
    }

    /** How long each message that carries the instant it was sent ("em") took to arrive. */
    public synchronized List<Long> atrasosMs() {
        return List.copyOf(atrasosMs);
    }

    /** Sequences of the public events, in the order they arrived. */
    public List<Long> sequencias() {
        return recebidas().stream().filter(mensagem -> mensagem.has("seq"))
                .filter(mensagem -> !mensagem.path("tipo").asText().equals("ESTADO_LOTE"))
                .map(mensagem -> mensagem.path("seq").asLong()).toList();
    }

    public boolean aberta() {
        return sessao.isOpen();
    }

    @Override
    public void close() {
        try {
            sessao.close();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
