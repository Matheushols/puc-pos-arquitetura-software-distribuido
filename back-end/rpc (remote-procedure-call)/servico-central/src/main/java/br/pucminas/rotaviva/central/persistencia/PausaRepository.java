package br.pucminas.rotaviva.central.persistencia;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** RF10: pauses reported by the driver; the driving-time rule itself uses the positions (RN10). */
@Repository
public class PausaRepository {

    private final JdbcClient jdbc;

    public PausaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void iniciar(long motoristaId, int veiculoId, Instant inicio) {
        jdbc.sql("""
                INSERT INTO pausa_informada (motorista_id, veiculo_id, inicio) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING""")
                .params(motoristaId, veiculoId, Timestamp.from(inicio)).update();
    }

    /** Closes the driver's last open pause. */
    public void encerrar(long motoristaId, Instant fim) {
        jdbc.sql("""
                UPDATE pausa_informada SET fim = ?
                WHERE motorista_id = ? AND fim IS NULL
                  AND inicio = (SELECT max(inicio) FROM pausa_informada WHERE motorista_id = ? AND fim IS NULL)""")
                .params(Timestamp.from(fim), motoristaId, motoristaId).update();
    }
}
