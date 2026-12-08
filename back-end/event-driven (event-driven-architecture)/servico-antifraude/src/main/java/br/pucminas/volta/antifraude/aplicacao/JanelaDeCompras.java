package br.pucminas.volta.antifraude.aplicacao;

import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.persistencia.AvaliacaoRepository;
import br.pucminas.volta.mensageria.redis.RedisTolerante;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * RN08, rule 1, with the sorted set of section 11.2: {@code af:compras:<user>}, member = purchase, score = purchase
 * time in milliseconds. The window is (t - 60 min, t], where t is the time of the purchase being evaluated.
 * <p>
 * If the set does not exist, Redis was wiped or the user had no purchase in the last hour: the set is rebuilt from
 * the database first, so a FLUSHALL never makes a suspicious purchase look normal. If Redis is down, the database
 * counts alone.
 */
@Component
public class JanelaDeCompras {

    static final Duration JANELA = Duration.ofMinutes(60);

    private final RedisTolerante redis;
    private final AvaliacaoRepository avaliacoes;

    public JanelaDeCompras(RedisTolerante redis, AvaliacaoRepository avaliacoes) {
        this.redis = redis;
        this.avaliacoes = avaliacoes;
    }

    /** @return purchases of the user in the window that ends at this purchase, this one included */
    public long contar(CompraEmAvaliacao compra) {
        return redis.consultar("janela de compras do antifraude", r -> contarNoRedis(r, compra))
                .orElseGet(() -> contarNoBanco(compra));
    }

    private Long contarNoRedis(StringRedisTemplate r, CompraEmAvaliacao compra) {
        String chave = "af:compras:" + compra.usuarioId();
        long fim = compra.compradaEm().toEpochMilli();
        long inicio = fim - JANELA.toMillis();
        if (!Boolean.TRUE.equals(r.hasKey(chave))) {
            reconstruir(r, chave, compra);
        }
        List<Object> respostas = r.execute(new SessionCallback<>() {
            @Override
            @SuppressWarnings({"unchecked", "rawtypes"})
            public List<Object> execute(RedisOperations operacoes) throws DataAccessException {
                operacoes.multi();
                operacoes.opsForZSet().add(chave, compra.compraId().toString(), fim);
                operacoes.opsForZSet().removeRangeByScore(chave, 0, inicio);
                operacoes.opsForZSet().count(chave, inicio + 1, fim);
                operacoes.expire(chave, JANELA);
                return operacoes.exec();
            }
        });
        return respostas == null || respostas.size() < 3 ? null : (Long) respostas.get(2);
    }

    private void reconstruir(StringRedisTemplate r, String chave, CompraEmAvaliacao compra) {
        for (Avaliacao anterior : anterioresNaJanela(compra)) {
            r.opsForZSet().add(chave, anterior.compraId().toString(), anterior.compradaEm().toEpochMilli());
        }
    }

    private long contarNoBanco(CompraEmAvaliacao compra) {
        return anterioresNaJanela(compra).stream()
                .filter(anterior -> !anterior.compraId().equals(compra.compraId()))
                .count() + 1;
    }

    private List<Avaliacao> anterioresNaJanela(CompraEmAvaliacao compra) {
        Instant fim = compra.compradaEm();
        return avaliacoes.naJanela(compra.usuarioId(), fim.minus(JANELA), fim);
    }
}
