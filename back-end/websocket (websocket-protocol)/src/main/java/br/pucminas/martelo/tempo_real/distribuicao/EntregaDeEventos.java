package br.pucminas.martelo.tempo_real.distribuicao;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.aplicacao.portas.Eventos;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens.Aviso;
import br.pucminas.martelo.tempo_real.sessoes.RegistroSessoes;
import br.pucminas.martelo.tempo_real.sessoes.SessaoCliente;

/**
 * Takes the events of an auction to the clients of this instance, always in sequence. Redis may lose a message or
 * bring two of them swapped, because each instance publishes after its own commit: the gap is filled from
 * PostgreSQL here, once, instead of by every client asking for it.
 */
@Component
public class EntregaDeEventos {

    private static final int MAXIMO_POR_BUSCA = 500;

    private final RegistroSessoes registro;
    private final AssinanteRedis assinante;
    private final Lotes lotes;
    private final Eventos eventos;
    private final EscritorMensagens escritor;
    private final ReentrantLock entradaESaida = new ReentrantLock();
    private final Map<String, Sala> salas = new ConcurrentHashMap<>();

    EntregaDeEventos(RegistroSessoes registro, AssinanteRedis assinante, Lotes lotes, Eventos eventos,
                     EscritorMensagens escritor) {
        this.registro = registro;
        this.assinante = assinante;
        this.lotes = lotes;
        this.eventos = eventos;
        this.escritor = escritor;
        assinante.entregarA(this::receber);
    }

    /** One auction with clients here: the last sequence of each lot already delivered to them. */
    private static final class Sala {

        private final ReentrantLock trava = new ReentrantLock();
        private final Map<Integer, Long> entregues = new HashMap<>();
        private volatile boolean assinada;
    }

    /** A connection may fall while its ENTRAR is still being processed: nobody would take it out again. */
    public void entrar(SessaoCliente sessao, String leilao) {
        entradaESaida.lock();
        try {
            if (registro.porId(sessao.id()).isEmpty()) {
                return;
            }
            registro.entrar(sessao, leilao);
            if (!salas.containsKey(leilao)) {
                abrirSala(leilao);
            }
        } finally {
            entradaESaida.unlock();
        }
    }

    public void sair(SessaoCliente sessao) {
        entradaESaida.lock();
        try {
            registro.sair(sessao).filter(leilao -> registro.doLeilao(leilao).isEmpty()).ifPresent(leilao -> {
                salas.remove(leilao);
                assinante.cancelar(leilao);
            });
        } finally {
            entradaESaida.unlock();
        }
    }

    /** Subscribes before reading where the lots are, so no event falls between the two. */
    private void abrirSala(String leilao) {
        Sala sala = new Sala();
        sala.trava.lock();
        try {
            salas.put(leilao, sala);
            sala.assinada = assinante.assinar(leilao);
            sala.entregues.putAll(lotes.sequencias(List.of(leilao)).getOrDefault(leilao, Map.of()));
        } catch (RuntimeException e) {
            salas.remove(leilao);
            throw e;
        } finally {
            sala.trava.unlock();
        }
    }

    private void receber(EventoPublicado publicado) {
        Sala sala = salas.get(publicado.leilao());
        if (sala == null) {
            return;
        }
        sala.trava.lock();
        try {
            long ultima = sala.entregues.getOrDefault(publicado.lote(), 0L);
            long seq = publicado.evento().sequencia();
            if (seq > ultima + 1) {
                buscarNoBanco(sala, publicado.leilao(), publicado.lote());
            } else if (seq == ultima + 1) {
                entregar(sala, publicado);
            }
        } finally {
            sala.trava.unlock();
        }
    }

    /** Covers the lost message that has no next one to reveal it, and the time without Redis (section 11.3). */
    @Scheduled(fixedDelayString = "${martelo.tempo-real.conferencia:1s}")
    void conferir() {
        lotes.sequencias(salas.keySet()).forEach(this::conferir);
        salas.forEach((leilao, sala) -> {
            if (!sala.assinada) {
                sala.assinada = assinante.assinar(leilao);
            }
        });
    }

    private void conferir(String leilao, Map<Integer, Long> noBanco) {
        Sala sala = salas.get(leilao);
        if (sala == null) {
            return;
        }
        sala.trava.lock();
        try {
            noBanco.forEach((lote, sequencia) -> {
                if (sequencia > sala.entregues.getOrDefault(lote, 0L)) {
                    buscarNoBanco(sala, leilao, lote);
                }
            });
        } finally {
            sala.trava.unlock();
        }
    }

    private void buscarNoBanco(Sala sala, String leilao, int lote) {
        long ultima = sala.entregues.getOrDefault(lote, 0L);
        for (EventoLote evento : eventos.depoisDe(leilao, lote, ultima, MAXIMO_POR_BUSCA)) {
            entregar(sala, new EventoPublicado(leilao, lote, evento));
        }
    }

    private void entregar(Sala sala, EventoPublicado publicado) {
        Aviso aviso = escritor.aviso(publicado, false);
        registro.doLeilao(publicado.leilao()).forEach(sessao -> sessao.entregar(aviso));
        sala.entregues.put(publicado.lote(), publicado.evento().sequencia());
    }
}
