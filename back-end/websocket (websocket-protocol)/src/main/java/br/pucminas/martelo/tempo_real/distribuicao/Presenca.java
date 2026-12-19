package br.pucminas.martelo.tempo_real.distribuicao;

import java.time.Duration;
import java.util.Map;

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

    private static final Duration VALIDADE = Duration.ofSeconds(15);

    private final RegistroSessoes registro;
    private final EscritorMensagens escritor;
    private final StringRedisTemplate redis;
    private final Instancia instancia;

    Presenca(RegistroSessoes registro, EscritorMensagens escritor, StringRedisTemplate redis, Instancia instancia) {
        this.registro = registro;
        this.escritor = escritor;
        this.redis = redis;
        this.instancia = instancia;
    }

    @Scheduled(fixedDelayString = "${martelo.tempo-real.presenca:5s}")
    void anunciar() {
        for (String leilao : registro.leiloes()) {
            String mensagem = escritor.presenca(leilao, conectados(leilao));
            registro.doLeilao(leilao).forEach(sessao -> sessao.enviar(mensagem));
        }
    }

    /** Without Redis, only who is here. The message also tells the app that the connection is alive. */
    private long conectados(String leilao) {
        int aqui = registro.doLeilao(leilao).size();
        try {
            String chave = "presenca:" + leilao;
            redis.opsForHash().put(chave, instancia.nome(), aqui + ":" + System.currentTimeMillis());
            redis.expire(chave, VALIDADE);
            return somar(redis.<String, String>opsForHash().entries(chave));
        } catch (DataAccessException e) {
            return aqui;
        }
    }

    private static long somar(Map<String, String> porInstancia) {
        long maisAntiga = System.currentTimeMillis() - VALIDADE.toMillis();
        return porInstancia.values().stream().map(valor -> valor.split(":"))
                .filter(partes -> Long.parseLong(partes[1]) >= maisAntiga)
                .mapToLong(partes -> Long.parseLong(partes[0])).sum();
    }
}
