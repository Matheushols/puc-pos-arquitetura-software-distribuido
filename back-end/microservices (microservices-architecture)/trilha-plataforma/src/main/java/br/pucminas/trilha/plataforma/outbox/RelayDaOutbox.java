package br.pucminas.trilha.plataforma.outbox;

import br.pucminas.trilha.plataforma.PlataformaProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Reads the outbox and publishes in creation order. If it stops between publishing and marking, the event goes out
 * again on the next round, which the idempotent consumers absorb (section 9.3).
 */
public class RelayDaOutbox {

    /** Only one instance of a service publishes at a time, so two relays never swap the order of one key. */
    private static final long TRAVA_DO_RELAY = 20_261_211L;

    private final JdbcTemplate jdbc;
    private final EnvioDeEventos envio;
    private final TransactionTemplate transacao;
    private final Clock relogio;
    private final PlataformaProperties.Outbox configuracao;

    public RelayDaOutbox(JdbcTemplate jdbc, EnvioDeEventos envio, TransactionTemplate transacao, Clock relogio,
                         PlataformaProperties propriedades) {
        this.jdbc = jdbc;
        this.envio = envio;
        this.transacao = transacao;
        this.relogio = relogio;
        this.configuracao = propriedades.outbox();
    }

    @Scheduled(fixedDelayString = "${trilha.outbox.intervalo-ms:200}", initialDelay = 1000)
    void publicarAutomaticamente() {
        if (configuracao.relayAutomatico()) {
            publicarPendentes();
        }
    }

    /** @return how many events were published and marked in this round */
    public int publicarPendentes() {
        Integer publicados = transacao.execute(status -> {
            if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class,
                    TRAVA_DO_RELAY))) {
                return 0;
            }
            List<EventoDeSaida> pendentes = jdbc.query("""
                            SELECT evento_id, topico, chave, envelope::text AS envelope, traceparent FROM outbox
                            WHERE publicado_em IS NULL ORDER BY sequencia LIMIT ?""",
                    (linha, n) -> new EventoDeSaida(linha.getObject("evento_id", UUID.class), linha.getString("topico"),
                            linha.getString("chave"), linha.getString("envelope"), linha.getString("traceparent")),
                    configuracao.lote());
            List<UUID> enviados = envio.enviarEmOrdem(pendentes);
            marcarPublicados(enviados);
            return enviados.size();
        });
        return publicados == null ? 0 : publicados;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS, initialDelay = 1)
    void apagarPublicadosAntigos() {
        jdbc.update("DELETE FROM outbox WHERE publicado_em < ?",
                Timestamp.from(relogio.instant().minus(configuracao.retencaoPublicados())));
    }

    private void marcarPublicados(List<UUID> enviados) {
        Timestamp agora = Timestamp.from(relogio.instant());
        jdbc.batchUpdate("UPDATE outbox SET publicado_em = ? WHERE evento_id = ?",
                enviados.stream().map(id -> new Object[]{agora, id}).toList());
    }
}
