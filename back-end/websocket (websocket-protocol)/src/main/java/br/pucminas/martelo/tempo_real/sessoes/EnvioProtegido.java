package br.pucminas.martelo.tempo_real.sessoes;

import java.io.IOException;
import java.time.Duration;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * The outgoing queue of one connection (section 10.5). Whoever sends only leaves the message here, and a virtual
 * thread of this connection writes to the network, so a slow client never holds the others. Spring's
 * ConcurrentWebSocketSessionDecorator writes in the caller's thread: with it, the first slow client would stop the
 * thread that delivers to everybody.
 */
final class EnvioProtegido {

    private final WebSocketSession sessao;
    private final int limiteDeBytes;
    private final long limiteDoEnvio;
    private final Runnable aoFicarLento;
    private final Queue<WebSocketMessage<?>> fila = new ConcurrentLinkedQueue<>();
    private final AtomicLong bytesNaFila = new AtomicLong();
    private final AtomicBoolean enviando = new AtomicBoolean();
    private volatile boolean parado;

    EnvioProtegido(WebSocketSession sessao, int limiteDeBytes, Duration limiteDoEnvio, Runnable aoFicarLento) {
        this.sessao = sessao;
        this.limiteDeBytes = limiteDeBytes;
        this.limiteDoEnvio = limiteDoEnvio.toNanos();
        this.aoFicarLento = aoFicarLento;
    }

    void enfileirar(WebSocketMessage<?> mensagem) {
        if (parado) {
            return;
        }
        if (bytesNaFila.addAndGet(mensagem.getPayloadLength()) > limiteDeBytes) {
            desistir();
            return;
        }
        fila.add(mensagem);
        acordar();
    }

    void parar() {
        parado = true;
        fila.clear();
    }

    private void acordar() {
        if (enviando.compareAndSet(false, true)) {
            Thread.ofVirtual().name("envio-" + sessao.getId()).start(this::esvaziar);
        }
    }

    private void esvaziar() {
        try {
            WebSocketMessage<?> mensagem;
            while (!parado && (mensagem = fila.poll()) != null) {
                enviar(mensagem);
                bytesNaFila.addAndGet(-mensagem.getPayloadLength());
            }
        } finally {
            enviando.set(false);
        }
        if (!parado && !fila.isEmpty()) {
            acordar();
        }
    }

    private void enviar(WebSocketMessage<?> mensagem) {
        long inicio = System.nanoTime();
        try {
            sessao.sendMessage(mensagem);
        } catch (IOException | RuntimeException e) {
            // a send that ran out of time is a slow client; the rest is a connection that is already closing
            if (System.nanoTime() - inicio >= limiteDoEnvio) {
                desistir();
            }
            parar();
        }
    }

    private void desistir() {
        parar();
        aoFicarLento.run();
    }
}
