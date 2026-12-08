package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.mensageria.MensageriaProperties;
import br.pucminas.volta.mensageria.redis.RedisTolerante;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Section 10.2, steps 1 and 6: Redis remembers processed events so most repeats never reach the database.
 * It is only a shortcut: an empty or absent Redis just means the database does the check.
 */
@Component
public class FiltroDeRepetidos {

    private final RedisTolerante redis;
    private final Duration validade;

    public FiltroDeRepetidos(RedisTolerante redis, MensageriaProperties propriedades) {
        this.redis = redis;
        this.validade = propriedades.consumidor().ttlFiltroRepetidos();
    }

    boolean jaProcessado(String consumidor, UUID eventoId) {
        return redis.consultar("filtro de repetidos", r -> r.hasKey(chave(consumidor, eventoId))).orElse(false);
    }

    /** Called only after the commit: marking before could hide an event that was never applied (T08). */
    void marcar(String consumidor, UUID eventoId) {
        redis.executar("filtro de repetidos", r -> r.opsForValue().set(chave(consumidor, eventoId), "1", validade));
    }

    static String chave(String consumidor, UUID eventoId) {
        return "evt:" + consumidor + ":" + eventoId;
    }
}
