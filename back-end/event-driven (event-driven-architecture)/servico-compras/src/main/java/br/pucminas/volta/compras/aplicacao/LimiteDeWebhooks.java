package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.config.ComprasProperties;
import br.pucminas.volta.mensageria.redis.RedisTolerante;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

/**
 * Section 11.1: {@code INCR rl:webhook:<store>:<minute>} with a 60 s expiry. Without Redis there is no per-store
 * limit for a while; the entry API still keeps its global limit.
 */
@Component
public class LimiteDeWebhooks {

    private static final Duration UM_MINUTO = Duration.ofSeconds(60);

    private final RedisTolerante redis;
    private final Clock relogio;
    private final int limitePorMinuto;

    public LimiteDeWebhooks(RedisTolerante redis, Clock relogio, ComprasProperties propriedades) {
        this.redis = redis;
        this.relogio = relogio;
        this.limitePorMinuto = propriedades.limiteWebhooksPorMinuto();
    }

    public void contar(UUID lojaId) {
        long segundo = relogio.instant().getEpochSecond();
        String chave = "rl:webhook:" + lojaId + ":" + segundo / 60;
        long recebidos = redis.consultar("limite de webhooks", r -> {
            Long contagem = r.opsForValue().increment(chave);
            if (contagem != null && contagem == 1) {
                r.expire(chave, UM_MINUTO);
            }
            return contagem;
        }).orElse(0L);
        if (recebidos > limitePorMinuto) {
            throw new LimiteExcedidoException(60 - segundo % 60);
        }
    }
}
