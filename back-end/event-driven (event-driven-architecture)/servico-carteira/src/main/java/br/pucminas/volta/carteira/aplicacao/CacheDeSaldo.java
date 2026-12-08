package br.pucminas.volta.carteira.aplicacao;

import br.pucminas.volta.carteira.dominio.Saldo;
import br.pucminas.volta.mensageria.redis.RedisTolerante;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Section 11.3: hash {@code saldo:<user>} with the balance and its version. The Lua script writes only a newer
 * version, so two writes arriving out of order never leave an old balance behind (T23). It is written after the
 * commit: the cache never shows a balance the database rolled back.
 */
@Component
public class CacheDeSaldo {

    private static final DefaultRedisScript<Long> GRAVAR =
            new DefaultRedisScript<>(lerScript(), Long.class);

    private final RedisTolerante redis;
    private final long validadeSegundos;

    public CacheDeSaldo(RedisTolerante redis, CarteiraProperties propriedades) {
        this.redis = redis;
        this.validadeSegundos = propriedades.validadeCacheSaldo().toSeconds();
    }

    public record SaldoEmCache(BigDecimal disponivel, BigDecimal pendente, long versao, Instant atualizadoEm) {
    }

    public void gravarDepoisDoCommit(UUID usuarioId, Saldo saldo, Instant atualizadoEm) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            gravar(usuarioId, saldo, atualizadoEm);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                gravar(usuarioId, saldo, atualizadoEm);
            }
        });
    }

    /** @return false when the cache already had this version or a newer one */
    public boolean gravar(UUID usuarioId, Saldo saldo, Instant atualizadoEm) {
        return redis.consultar("cache de saldo", r -> r.execute(GRAVAR, List.of(chave(usuarioId)),
                        saldo.disponivel().toPlainString(), saldo.pendente().toPlainString(),
                        String.valueOf(saldo.versao()), atualizadoEm.toString(), String.valueOf(validadeSegundos)))
                .map(gravado -> gravado == 1L)
                .orElse(false);
    }

    public Optional<SaldoEmCache> ler(UUID usuarioId) {
        return redis.consultar("cache de saldo", r -> r.<String, String>opsForHash().entries(chave(usuarioId)))
                .filter(campos -> !campos.isEmpty())
                .map(CacheDeSaldo::converter);
    }

    private static SaldoEmCache converter(Map<String, String> campos) {
        return new SaldoEmCache(new BigDecimal(campos.get("disponivel")), new BigDecimal(campos.get("pendente")),
                Long.parseLong(campos.get("versao")), Instant.parse(campos.get("atualizadoEm")));
    }

    private static String chave(UUID usuarioId) {
        return "saldo:" + usuarioId;
    }

    private static String lerScript() {
        try {
            return new ClassPathResource("redis/gravar-saldo.lua").getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
