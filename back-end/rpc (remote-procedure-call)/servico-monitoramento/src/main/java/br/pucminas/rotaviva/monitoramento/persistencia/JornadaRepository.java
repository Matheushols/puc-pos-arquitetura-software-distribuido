package br.pucminas.rotaviva.monitoramento.persistencia;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.monitoramento.regras.EstadoJornada;

@Repository
public class JornadaRepository {

    private final JdbcClient jdbc;

    public JornadaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public EstadoJornada estado(long motoristaId) {
        return jdbc.sql("SELECT * FROM jornada_estado WHERE motorista_id = ?").param(motoristaId)
                .query((linha, n) -> new EstadoJornada(
                        Duration.ofSeconds(linha.getInt("direcao_continua_s")),
                        linha.getTimestamp("ultima_posicao").toInstant(),
                        linha.getInt("ultima_velocidade"),
                        linha.getTimestamp("parado_desde") == null ? null
                                : linha.getTimestamp("parado_desde").toInstant(),
                        linha.getBoolean("aviso_emitido"),
                        linha.getBoolean("limite_emitido")))
                .optional()
                .orElseGet(EstadoJornada::inicial);
    }

    public void salvar(long motoristaId, EstadoJornada estado) {
        jdbc.sql("""
                INSERT INTO jornada_estado (motorista_id, direcao_continua_s, ultima_posicao, ultima_velocidade,
                                            parado_desde, aviso_emitido, limite_emitido)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (motorista_id) DO UPDATE SET
                    direcao_continua_s = EXCLUDED.direcao_continua_s, ultima_posicao = EXCLUDED.ultima_posicao,
                    ultima_velocidade = EXCLUDED.ultima_velocidade, parado_desde = EXCLUDED.parado_desde,
                    aviso_emitido = EXCLUDED.aviso_emitido, limite_emitido = EXCLUDED.limite_emitido""")
                .params(motoristaId, (int) estado.direcaoContinua().toSeconds(),
                        Timestamp.from(estado.ultimaPosicao()), estado.ultimaVelocidade(),
                        estado.paradoDesde() == null ? null : Timestamp.from(estado.paradoDesde()),
                        estado.avisoEmitido(), estado.limiteEmitido())
                .update();
    }

    /** JORNADA_DIA: adds driving and stopped time to the driver's day and records the continuous driving. */
    public void somarAoDia(long motoristaId, LocalDate dia, Duration direcao, Duration parado,
            Duration direcaoContinua, Instant quando) {
        jdbc.sql("""
                INSERT INTO jornada_dia (motorista_id, dia, direcao_continua_s, direcao_total_s, pausas_s,
                                         atualizada_em)
                VALUES (:motorista, :dia, :continua, :direcao, :parado, :quando)
                ON CONFLICT (motorista_id, dia) DO UPDATE SET
                    direcao_continua_s = :continua,
                    direcao_total_s = jornada_dia.direcao_total_s + :direcao,
                    pausas_s = jornada_dia.pausas_s + :parado,
                    atualizada_em = :quando""")
                .param("motorista", motoristaId)
                .param("dia", dia)
                .param("continua", (int) direcaoContinua.toSeconds())
                .param("direcao", (int) direcao.toSeconds())
                .param("parado", (int) parado.toSeconds())
                .param("quando", Timestamp.from(quando))
                .update();
    }
}
