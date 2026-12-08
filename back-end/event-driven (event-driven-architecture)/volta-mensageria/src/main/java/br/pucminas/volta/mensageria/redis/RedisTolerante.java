package br.pucminas.volta.mensageria.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Every Redis call goes through here. If Redis is down or slow, the call answers "nothing" instead of failing,
 * and the caller falls back to its database (section 11.1): slower, never wrong.
 */
@Component
public class RedisTolerante {

    private static final Logger LOG = LoggerFactory.getLogger(RedisTolerante.class);

    private final StringRedisTemplate redis;

    public RedisTolerante(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public <T> Optional<T> consultar(String finalidade, Function<StringRedisTemplate, T> comando) {
        try {
            return Optional.ofNullable(comando.apply(redis));
        } catch (DataAccessException e) {
            avisar(finalidade, e);
            return Optional.empty();
        }
    }

    /** @return false when Redis could not run the command */
    public boolean executar(String finalidade, Consumer<StringRedisTemplate> comando) {
        try {
            comando.accept(redis);
            return true;
        } catch (DataAccessException e) {
            avisar(finalidade, e);
            return false;
        }
    }

    private static void avisar(String finalidade, DataAccessException e) {
        LOG.warn("Redis indisponível ({}): seguindo sem ele. {}", finalidade, e.getMessage());
    }
}
