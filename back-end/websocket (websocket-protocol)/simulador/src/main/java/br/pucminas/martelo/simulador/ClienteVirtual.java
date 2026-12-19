package br.pucminas.martelo.simulador;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;

/** The app of section 10: connects, follows the sequence, notices silence, and comes back with a new ticket. */
final class ClienteVirtual implements WebSocket.Listener {

    private static final Duration SILENCIO = Duration.ofSeconds(35);
    private static final int SAIU = 1000;
    private static final int ORIGEM_RECUSADA = 1008;
    private static final int MENSAGEM_GRANDE = 1009;
    private static final int MENSAGENS_DEMAIS = 4029;

    private final String usuario;
    private final String leilao;
    private final HttpClient http;
    private final ApiMartelo api;
    private final Configuracao configuracao;
    private final Relatorio relatorio;
    private final Consumer<JsonNode> aoReceber;
    private final Sequencias sequencias = new Sequencias();
    private final Espera espera = new Espera(ThreadLocalRandom.current());
    private final StringBuilder parcial = new StringBuilder();
    private volatile WebSocket conexao;
    private volatile long ultimoSinal;
    private volatile long caiuEm;
    private volatile boolean terminado;

    ClienteVirtual(String usuario, String leilao, HttpClient http, ApiMartelo api, Configuracao configuracao,
                   Relatorio relatorio, Consumer<JsonNode> aoReceber) {
        this.usuario = usuario;
        this.leilao = leilao;
        this.http = http;
        this.api = api;
        this.configuracao = configuracao;
        this.relatorio = relatorio;
        this.aoReceber = aoReceber;
    }

    /** Blocks until it is in, trying again with a growing wait. */
    void conectar() {
        while (!terminado) {
            try {
                abrir();
                return;
            } catch (RuntimeException e) {
                relatorio.falhaAoConectar(e);
                dormir(espera.proxima());
            }
        }
    }

    private void abrir() {
        URI endereco = URI.create(configuracao.alvo() + "?ticket=" + api.tiquete(usuario));
        parcial.setLength(0);
        ultimoSinal = System.nanoTime();
        http.newWebSocketBuilder().header("Origin", configuracao.origem())
                .subprotocols("martelo.v1").connectTimeout(Duration.ofSeconds(10))
                .buildAsync(endereco, this).join();
        espera.conectou();
        entrar();
    }

    /** Before any message or close of this connection, so none of them finds the old one here. */
    @Override
    public void onOpen(WebSocket ws) {
        conexao = ws;
        ws.request(1);
    }

    private void entrar() {
        Map<String, Object> mensagem = new LinkedHashMap<>();
        mensagem.put("tipo", "ENTRAR");
        mensagem.put("leilao", leilao);
        mensagem.put("dados", Map.of("ultimaSequencia", sequencias.ultimas()));
        enviar(mensagem);
    }

    void lancar(int lote, String valor, String idCliente) {
        enviar(Map.of("tipo", "DAR_LANCE", "leilao", leilao, "lote", lote, "dados",
                Map.of("valor", valor, "idCliente", idCliente,
                        "seqConhecida", sequencias.ultimas().getOrDefault(lote, 0L))));
    }

    void comandar(String tipo, int lote) {
        enviar(Map.of("tipo", tipo, "leilao", leilao, "lote", lote));
    }

    /** The HttpClient allows one send at a time in each connection. */
    private synchronized void enviar(Object mensagem) {
        WebSocket atual = conexao;
        if (atual != null && !atual.isOutputClosed()) {
            try {
                atual.sendText(ApiMartelo.JSON.writeValueAsString(mensagem), true).get(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                atual.abort();
            }
        }
    }

    @Override
    public CompletionStage<?> onText(WebSocket ws, CharSequence texto, boolean ultima) {
        ultimoSinal = System.nanoTime();
        parcial.append(texto);
        if (ultima) {
            String mensagem = parcial.toString();
            parcial.setLength(0);
            receber(mensagem);
        }
        ws.request(1);
        return null;
    }

    /** The HttpClient answers the ping by itself. */
    @Override
    public CompletionStage<?> onPing(WebSocket ws, java.nio.ByteBuffer dados) {
        ultimoSinal = System.nanoTime();
        ws.request(1);
        return null;
    }

    private void receber(String texto) {
        JsonNode mensagem = ler(texto);
        String tipo = mensagem.path("tipo").asText();
        if (tipo.equals("ESTADO_LOTE")) {
            sequencias.estado(mensagem.path("lote").asInt(), mensagem.path("seq").asLong());
            voltou();
        } else if (mensagem.has("seq") && !emSequencia(mensagem)) {
            return;
        }
        aoReceber.accept(mensagem);
    }

    private boolean emSequencia(JsonNode mensagem) {
        boolean recuperada = mensagem.at("/dados/recuperado").asBoolean();
        return switch (sequencias.receber(mensagem.path("lote").asInt(), mensagem.path("seq").asLong())) {
            case ENTREGAR -> {
                relatorio.evento(mensagem, recuperada);
                yield true;
            }
            case IGNORAR_REPETIDA -> {
                relatorio.repetida();
                yield false;
            }
            case PEDIR_RECUPERACAO -> {
                relatorio.buraco();
                Thread.ofVirtual().start(this::entrar);
                yield false;
            }
        };
    }

    private void voltou() {
        if (caiuEm != 0) {
            relatorio.reconectou(Duration.ofNanos(System.nanoTime() - caiuEm));
            caiuEm = 0;
        }
    }

    @Override
    public CompletionStage<?> onClose(WebSocket ws, int codigo, String motivo) {
        caiu(ws, codigo);
        return null;
    }

    @Override
    public void onError(WebSocket ws, Throwable erro) {
        caiu(ws, 1006);
    }

    /** Called every few seconds: 35 s without any message means the connection is dead (section 10.1). */
    void verificarSilencio() {
        WebSocket atual = conexao;
        if (atual != null && System.nanoTime() - ultimoSinal > SILENCIO.toNanos()) {
            atual.abort();
            caiu(atual, 1006);
        }
    }

    private synchronized void caiu(WebSocket ws, int codigo) {
        if (terminado || ws != conexao) {
            return;
        }
        conexao = null;
        caiuEm = System.nanoTime();
        relatorio.caiu(codigo);
        if (codigo == SAIU || codigo == ORIGEM_RECUSADA || codigo == MENSAGEM_GRANDE) {
            terminado = true;
            return;
        }
        Duration antes = codigo == MENSAGENS_DEMAIS ? Duration.ofSeconds(10) : espera.proxima();
        Thread.ofVirtual().start(() -> {
            dormir(antes);
            conectar();
        });
    }

    /** Pulls the cable: no close frame, as when the 4G signal goes away. Comes back only with {@link #conectar()}. */
    synchronized void perderSinal() {
        WebSocket atual = conexao;
        conexao = null;
        caiuEm = System.nanoTime();
        if (atual != null) {
            atual.abort();
        }
    }

    void terminar() {
        terminado = true;
        WebSocket atual = conexao;
        if (atual != null) {
            atual.abort();
        }
    }

    boolean conectado() {
        return conexao != null;
    }

    Map<Integer, Long> ultimas() {
        return sequencias.ultimas();
    }

    private static JsonNode ler(String texto) {
        try {
            return ApiMartelo.JSON.readTree(texto);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("mensagem ilegível: " + texto, e);
        }
    }

    private static void dormir(Duration quanto) {
        try {
            Thread.sleep(quanto);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
