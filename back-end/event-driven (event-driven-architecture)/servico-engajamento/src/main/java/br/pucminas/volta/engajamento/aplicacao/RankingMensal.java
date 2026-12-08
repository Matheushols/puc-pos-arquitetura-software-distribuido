package br.pucminas.volta.engajamento.aplicacao;

import br.pucminas.volta.engajamento.persistencia.CompraConfirmadaLocalRepository;
import br.pucminas.volta.engajamento.persistencia.TotalDoUsuario;
import br.pucminas.volta.mensageria.redis.RedisTolerante;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * RN15 in the sorted set {@code ranking:<aaaa-mm>} (section 11). The database keeps the purchases, so a missing
 * ranking is rebuilt from it on the next read: FLUSHALL only costs one slower read.
 */
@Service
public class RankingMensal {

    private static final int TAMANHO = 10;
    private static final String MARCADOR = "-";
    private static final DefaultRedisScript<Long> SOMAR = script("redis/somar-no-ranking.lua");
    private static final DefaultRedisScript<Long> RECONSTRUIR = script("redis/reconstruir-ranking.lua");

    private final RedisTolerante redis;
    private final CompraConfirmadaLocalRepository compras;
    private final EngajamentoProperties propriedades;

    public RankingMensal(RedisTolerante redis, CompraConfirmadaLocalRepository compras,
                         EngajamentoProperties propriedades) {
        this.redis = redis;
        this.compras = compras;
        this.propriedades = propriedades;
    }

    public record Posicao(int posicao, UUID usuarioId, BigDecimal total) {
    }

    public YearMonth mesDe(Instant instante) {
        return YearMonth.from(instante.atZone(propriedades.fuso()));
    }

    /** Runs after the commit, so a rolled-back purchase never reaches the ranking. */
    public void somarDepoisDoCommit(UUID usuarioId, BigDecimal valor, Instant confirmadaEm) {
        String chave = chave(mesDe(confirmadaEm));
        Runnable somar = () -> redis.executar("ranking", r -> r.execute(SOMAR, List.of(chave), valor.toPlainString(),
                usuarioId.toString()));
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            somar.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                somar.run();
            }
        });
    }

    public List<Posicao> top10(YearMonth mes) {
        String chave = chave(mes);
        if (!redis.consultar("ranking", r -> r.hasKey(chave)).orElseThrow(RankingIndisponivelException::new)) {
            reconstruir(mes, chave);
        }
        Set<ZSetOperations.TypedTuple<String>> topo = redis
                .consultar("ranking", r -> r.opsForZSet().reverseRangeWithScores(chave, 0, TAMANHO))
                .orElseThrow(RankingIndisponivelException::new);
        List<Posicao> posicoes = new ArrayList<>();
        AtomicInteger posicao = new AtomicInteger();
        topo.stream()
                .filter(item -> !MARCADOR.equals(item.getValue()))
                .limit(TAMANHO)
                .forEach(item -> posicoes.add(new Posicao(posicao.incrementAndGet(), UUID.fromString(item.getValue()),
                        BigDecimal.valueOf(item.getScore()).setScale(2, RoundingMode.HALF_UP))));
        return posicoes;
    }

    private void reconstruir(YearMonth mes, String chave) {
        Instant inicio = mes.atDay(1).atStartOfDay(propriedades.fuso()).toInstant();
        Instant fim = mes.plusMonths(1).atDay(1).atStartOfDay(propriedades.fuso()).toInstant();
        List<String> argumentos = new ArrayList<>();
        argumentos.add(String.valueOf(propriedades.validadeRanking().toSeconds()));
        for (TotalDoUsuario total : compras.totaisEntre(inicio, fim)) {
            argumentos.add(total.total().toPlainString());
            argumentos.add(total.usuarioId().toString());
        }
        redis.consultar("ranking", r -> r.execute(RECONSTRUIR, List.of(chave), argumentos.toArray()))
                .orElseThrow(RankingIndisponivelException::new);
    }

    private static String chave(YearMonth mes) {
        return "ranking:" + mes;
    }

    private static DefaultRedisScript<Long> script(String caminho) {
        try {
            return new DefaultRedisScript<>(new ClassPathResource(caminho).getContentAsString(StandardCharsets.UTF_8),
                    Long.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
