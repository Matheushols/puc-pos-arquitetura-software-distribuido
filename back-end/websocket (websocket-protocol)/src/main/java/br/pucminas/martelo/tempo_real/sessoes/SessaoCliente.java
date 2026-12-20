package br.pucminas.martelo.tempo_real.sessoes;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;

import br.pucminas.martelo.seguranca.Identidade;
import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens.Aviso;
import br.pucminas.martelo.tempo_real.protocolo.Protocolo;
import jakarta.websocket.Session;

/** One open connection: who it belongs to, what it already received and whether it still answers. */
public final class SessaoCliente {

    private static final Logger LOG = LoggerFactory.getLogger(SessaoCliente.class);
    private static final String PRAZO_DO_TOMCAT = "org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT";

    private final WebSocketSession sessao;
    private final Identidade identidade;
    private final EnvioProtegido envio;
    private final AtomicReference<CloseStatus> fechamento = new AtomicReference<>();
    private final ReentrantLock trava = new ReentrantLock();
    private final Map<Integer, Long> entregues = new HashMap<>();
    private List<Aviso> emEspera;
    private String leilao;
    private volatile long ultimoPong = System.nanoTime();
    private volatile long ultimoPing = System.nanoTime();

    public SessaoCliente(WebSocketSession sessao, Identidade identidade, PropriedadesTempoReal propriedades) {
        this.sessao = sessao;
        this.identidade = identidade;
        this.envio = new EnvioProtegido(sessao, propriedades.bufferBytes(), propriedades.envio(),
                () -> fechar(Protocolo.CLIENTE_LENTO));
        limitarEnvio(propriedades.envio());
    }

    private void limitarEnvio(Duration prazo) {
        if (sessao instanceof NativeWebSocketSession nativa && nativa.getNativeSession() instanceof Session tomcat) {
            tomcat.getUserProperties().put(PRAZO_DO_TOMCAT, prazo.toMillis());
        }
    }

    public String id() {
        return sessao.getId();
    }

    public UUID usuarioId() {
        return identidade.usuarioId();
    }

    public boolean tem(String papel) {
        return identidade.tem(papel);
    }

    public void enviar(String mensagem) {
        envio.enfileirar(new TextMessage(mensagem));
    }

    /** Live events wait from here until the recovered ones have been sent. */
    public void iniciarSincronizacao(String codigo) {
        comTrava(() -> {
            leilao = codigo;
            entregues.clear();
            emEspera = new ArrayList<>();
        });
    }

    /** {@code recuperadas}: up to which sequence of each lot this client is already informed. */
    public void concluirSincronizacao(Map<Integer, Long> recuperadas) {
        comTrava(() -> {
            entregues.putAll(recuperadas);
            List<Aviso> chegaramDurante = emEspera == null ? List.of() : emEspera;
            emEspera = null;
            chegaramDurante.forEach(this::entregarSeNovo);
        });
    }

    public void entregar(Aviso aviso) {
        comTrava(() -> {
            if (emEspera != null) {
                emEspera.add(aviso);
            } else {
                entregarSeNovo(aviso);
            }
        });
    }

    /** An event of the auction it has just left may still arrive: the sequences are of another lot. */
    private void entregarSeNovo(Aviso aviso) {
        if (aviso.leilao().equals(leilao) && aviso.seq() > entregues.getOrDefault(aviso.lote(), 0L)) {
            entregues.put(aviso.lote(), aviso.seq());
            aviso.para(usuarioId()).forEach(this::enviar);
        }
    }

    private void comTrava(Runnable acao) {
        trava.lock();
        try {
            acao.run();
        } finally {
            trava.unlock();
        }
    }

    void pingSeDevido(Duration intervalo) {
        if (passou(ultimoPing, intervalo)) {
            ultimoPing = System.nanoTime();
            envio.enfileirar(new PingMessage());
        }
    }

    public void recebeuPong() {
        ultimoPong = System.nanoTime();
    }

    boolean semPongHa(Duration limite) {
        return passou(ultimoPong, limite);
    }

    /** The login is checked with the real clock, and not with the one of the auction. */
    boolean loginExpirado() {
        return !Instant.now().isBefore(identidade.expiraEm());
    }

    private static boolean passou(long desde, Duration quanto) {
        return System.nanoTime() - desde >= quanto.toNanos();
    }

    /** The first reason wins. Closing also writes to the network, so it never happens in the caller's thread. */
    public void fechar(CloseStatus status) {
        if (fechamento.compareAndSet(null, status)) {
            envio.parar();
            Thread.ofVirtual().name("fechamento-" + id()).start(() -> fecharAgora(status));
        }
    }

    private void fecharAgora(CloseStatus status) {
        try {
            sessao.close(status);
        } catch (IOException | RuntimeException e) {
            LOG.debug("conexão {} já estava fechada: {}", id(), e.getMessage());
        }
    }

    /** Why the server closed it, or the status that came from the client. */
    public CloseStatus motivo(CloseStatus doCliente) {
        fechamento.compareAndSet(null, doCliente);
        envio.parar();
        return fechamento.get();
    }
}
