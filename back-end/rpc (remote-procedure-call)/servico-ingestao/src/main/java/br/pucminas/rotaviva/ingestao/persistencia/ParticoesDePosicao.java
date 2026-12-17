package br.pucminas.rotaviva.ingestao.persistencia;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.ingestao.PropriedadesIngestao;

/**
 * Monthly partitions of POSICAO (section 11.3): the current month and the next one always exist, and
 * months past the retention are detached, ready to be exported to cheap storage and dropped.
 */
@Component
public class ParticoesDePosicao {

    private static final Logger log = LoggerFactory.getLogger(ParticoesDePosicao.class);
    private static final DateTimeFormatter SUFIXO = DateTimeFormatter.ofPattern("yyyy_MM");

    private final JdbcClient jdbc;
    private final Clock relogio;
    private final int retencaoMeses;

    public ParticoesDePosicao(JdbcClient jdbc, Clock relogio, PropriedadesIngestao propriedades) {
        this.jdbc = jdbc;
        this.relogio = relogio;
        this.retencaoMeses = propriedades.retencaoMeses();
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 15 3 * * *", zone = "America/Sao_Paulo")
    public void manter() {
        YearMonth atual = YearMonth.from(LocalDate.now(relogio.withZone(ZoneOffset.UTC)));
        garantir(atual);
        garantir(atual.plusMonths(1));
        desanexarAntesDe(atual.minusMonths(retencaoMeses));
    }

    private void garantir(YearMonth mes) {
        try {
            jdbc.sql("SELECT garantir_particao_do_mes(?)").param(mes.atDay(1)).query(String.class).single();
        } catch (RuntimeException e) {
            // The DEFAULT partition may already hold rows of that month: they stay there, nothing is lost.
            log.warn("particao de {} nao criada: {}", mes, e.getMessage());
        }
    }

    private void desanexarAntesDe(YearMonth limite) {
        List<String> antigas = jdbc.sql("""
                SELECT filha.relname FROM pg_inherits
                JOIN pg_class filha ON filha.oid = pg_inherits.inhrelid
                JOIN pg_class mae ON mae.oid = pg_inherits.inhparent
                WHERE mae.relname = 'posicao' AND filha.relname ~ '^posicao_[0-9]{4}_[0-9]{2}$'""")
                .query(String.class).list();
        String sufixoLimite = limite.format(SUFIXO);
        antigas.stream()
                .filter(nome -> nome.substring("posicao_".length()).compareTo(sufixoLimite) < 0)
                .forEach(this::desanexar);
    }

    private void desanexar(String particao) {
        jdbc.sql("ALTER TABLE posicao DETACH PARTITION " + particao).update();
        jdbc.sql("ALTER TABLE " + particao + " RENAME TO arquivo_" + particao).update();
        log.info("particao {} desanexada para arquivamento (retencao de {} meses)", particao, retencaoMeses);
    }
}
