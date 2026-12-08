package br.pucminas.volta.engajamento.aplicacao;

import br.pucminas.volta.engajamento.persistencia.CompraConfirmadaLocalRepository;
import br.pucminas.volta.engajamento.persistencia.TotalDoUsuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * RN15 without Redis: each read adds up the confirmed purchases of the month in the database. Ties keep the order the
 * sorted set gave (the greater id first), so both versions answer the same list.
 */
@Service
public class RankingMensal {

    private static final int TAMANHO = 10;

    private final CompraConfirmadaLocalRepository compras;
    private final EngajamentoProperties propriedades;

    public RankingMensal(CompraConfirmadaLocalRepository compras, EngajamentoProperties propriedades) {
        this.compras = compras;
        this.propriedades = propriedades;
    }

    public record Posicao(int posicao, UUID usuarioId, BigDecimal total) {
    }

    public YearMonth mesDe(Instant instante) {
        return YearMonth.from(instante.atZone(propriedades.fuso()));
    }

    @Transactional(readOnly = true)
    public List<Posicao> top10(YearMonth mes) {
        Instant inicio = mes.atDay(1).atStartOfDay(propriedades.fuso()).toInstant();
        Instant fim = mes.plusMonths(1).atDay(1).atStartOfDay(propriedades.fuso()).toInstant();
        AtomicInteger posicao = new AtomicInteger();
        return compras.totaisEntre(inicio, fim).stream()
                .sorted(Comparator.comparing(TotalDoUsuario::total)
                        .thenComparing(total -> total.usuarioId().toString()).reversed())
                .limit(TAMANHO)
                .map(total -> new Posicao(posicao.incrementAndGet(), total.usuarioId(),
                        total.total().setScale(2, RoundingMode.HALF_UP)))
                .toList();
    }
}
