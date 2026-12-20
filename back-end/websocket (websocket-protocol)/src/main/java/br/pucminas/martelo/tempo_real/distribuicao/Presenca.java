package br.pucminas.martelo.tempo_real.distribuicao;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.pucminas.martelo.aplicacao.Instancia;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens;
import br.pucminas.martelo.tempo_real.sessoes.RegistroSessoes;

/** RF09: each instance writes its own count in Redis and adds up the recent ones. */
@Component
class Presenca {

    private static final Logger LOG = LoggerFactory.getLogger(Presenca.class);
    private static final Duration VALIDADE = Duration.ofSeconds(15);

    private final RegistroSessoes registro;
    private final EscritorMensagens escritor;
    private final StringRedisTemplate redis;
    private final Instancia instancia;
    private final ReentrantLock trava = new ReentrantLock();
    private Set<String> anunciados = Set.of();

    Presenca(RegistroSessoes registro, EscritorMensagens escritor, StringRedisTemplate redis, Instancia instancia) {
        this.registro = registro;
        this.escritor = escritor;
        this.redis = redis;
        this.instancia = instancia;
    }

    @Scheduled(fixedDelayString = "${martelo.tempo-real.presenca:5s}")
    void anunciar() {
        trava.lock();
        try {
            Set<String> comClientes = registro.leiloes();
            for (String leilao : comClientes) {
                String mensagem = escritor.presenca(leilao, conectados(leilao));
                registro.doLeilao(leilao).forEach(sessao -> sessao.enviar(mensagem));
            }
            anunciados.stream().filter(leilao -> !comClientes.contains(leilao)).forEach(this::retirar);
            anunciados = comClientes;
        } finally {
            trava.unlock();
        }
    }

    /** After {@code SaidaDaInstancia} closed the connections: one last round takes this instance out of the sum. */
    @EventListener(ContextClosedEvent.class)
    void despedir() {
        anunciar();
    }

    /** Only an instance that crashed still counts until {@link #VALIDADE}. */
    private void retirar(String leilao) {
        try {
            redis.opsForHash().delete(chave(leilao), instancia.nome());
        } catch (DataAccessException e) {
            LOG.debug("presença do leilão {} não retirada, vence sozinha: {}", leilao, e.getMessage());
        }
    }

    /** Without Redis, only who is here. The message also tells the app that the connection is alive. */
    private long conectados(String leilao) {
        int aqui = registro.doLeilao(leilao).size();
        try {
            String chave = chave(leilao);
            redis.opsForHash().put(chave, instancia.nome(), aqui + ":" + System.currentTimeMillis());
            redis.expire(chave, VALIDADE);
            return somar(redis.<String, String>opsForHash().entries(chave));
        } catch (DataAccessException e) {
            return aqui;
        }
    }

    private static String chave(String leilao) {
        return "presenca:" + leilao;
    }

    private static long somar(Map<String, String> porInstancia) {
        long maisAntiga = System.currentTimeMillis() - VALIDADE.toMillis();
        return porInstancia.values().stream().map(valor -> valor.split(":"))
                .filter(partes -> Long.parseLong(partes[1]) >= maisAntiga)
                .mapToLong(partes -> Long.parseLong(partes[0])).sum();
    }
}
