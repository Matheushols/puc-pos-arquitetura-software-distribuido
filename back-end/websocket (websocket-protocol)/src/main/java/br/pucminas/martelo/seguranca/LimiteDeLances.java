package br.pucminas.martelo.seguranca;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/** Messages per second of a connection, counted in Redis. The second starts at the first message. */
@Component
public class LimiteDeLances {

    private static final Logger LOG = LoggerFactory.getLogger(LimiteDeLances.class);
    private static final RedisScript<Long> CONTAR = new DefaultRedisScript<>("""
            local total = redis.call('INCR', KEYS[1])
            if total == 1 then redis.call('PEXPIRE', KEYS[1], 1000) end
            return total
            """, Long.class);

    private final StringRedisTemplate redis;
    private final int porSegundo;

    LimiteDeLances(StringRedisTemplate redis, @Value("${martelo.tempo-real.mensagens-por-segundo:5}") int porSegundo) {
        this.redis = redis;
        this.porSegundo = porSegundo;
    }

    /** Without Redis the auction goes on: the bids are decided by PostgreSQL. */
    public boolean permitir(String sessaoId) {
        try {
            Long total = redis.execute(CONTAR, List.of("limite:" + sessaoId));
            return total == null || total <= porSegundo;
        } catch (DataAccessException e) {
            LOG.warn("limite de mensagens sem Redis: {}", e.getMessage());
            return true;
        }
    }
}
