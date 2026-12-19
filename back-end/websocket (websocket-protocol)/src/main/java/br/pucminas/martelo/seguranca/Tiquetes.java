package br.pucminas.martelo.seguranca;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Section 18: the browser cannot send headers in the handshake, so the URL carries a single-use ticket. */
@Component
public class Tiquetes {

    private static final int BYTES = 24;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final Duration validade;

    Tiquetes(StringRedisTemplate redis, ObjectMapper json,
             @Value("${martelo.tempo-real.tiquete:30s}") Duration validade) {
        this.redis = redis;
        this.json = json;
        this.validade = validade;
    }

    public String emitir(Identidade identidade) {
        String tiquete = "tk_" + aleatorio();
        Boolean novo = redis.opsForValue().setIfAbsent(chave(tiquete), escrever(identidade), validade);
        if (!Boolean.TRUE.equals(novo)) {
            throw new IllegalStateException("tíquete repetido");
        }
        return tiquete;
    }

    /** GETDEL: of two connections with the same ticket, only one finds it. */
    public Optional<Identidade> resgatar(String tiquete) {
        return tiquete == null ? Optional.empty()
                : Optional.ofNullable(redis.opsForValue().getAndDelete(chave(tiquete))).map(this::ler);
    }

    public Duration validade() {
        return validade;
    }

    private static String aleatorio() {
        byte[] bytes = new byte[BYTES];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String chave(String tiquete) {
        return "tiquete:" + tiquete;
    }

    private String escrever(Identidade identidade) {
        try {
            return json.writeValueAsString(identidade);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Identidade ler(String texto) {
        try {
            return json.readValue(texto, Identidade.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
