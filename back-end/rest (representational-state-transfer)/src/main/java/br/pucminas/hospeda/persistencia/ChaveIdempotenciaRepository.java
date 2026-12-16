package br.pucminas.hospeda.persistencia;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Section 9.4: the Idempotency-Key of each partner, with the response it produced. */
@Repository
public class ChaveIdempotenciaRepository {

    public enum Estado { EM_PROCESSAMENTO, CONCLUIDA }

    public record Registro(String hashRequisicao, Estado estado, Integer statusResposta, String cabecalhosResposta,
                           String corpoResposta, Instant iniciadaEm, Instant expiraEm) {
    }

    private final JdbcClient jdbc;

    ChaveIdempotenciaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Takes the key for this request. False when somebody already holds it. */
    public boolean reservar(String parceiroId, UUID chave, String hash, Instant agora, Instant expiraEm) {
        return jdbc.sql("""
                        INSERT INTO chave_idempotencia (parceiro_id, chave, hash_requisicao, estado, iniciada_em,
                                                        expira_em)
                        VALUES (?, ?, ?, 'EM_PROCESSAMENTO', ?, ?)
                        ON CONFLICT (parceiro_id, chave) DO NOTHING""")
                .params(parceiroId, chave, hash, Timestamp.from(agora), Timestamp.from(expiraEm))
                .update() == 1;
    }

    public Optional<Registro> buscar(String parceiroId, UUID chave) {
        return jdbc.sql("SELECT * FROM chave_idempotencia WHERE parceiro_id = ? AND chave = ?")
                .params(parceiroId, chave)
                .query((rs, n) -> new Registro(rs.getString("hash_requisicao"),
                        Estado.valueOf(rs.getString("estado")), (Integer) rs.getObject("status_resposta"),
                        rs.getString("cabecalhos_resposta"), rs.getString("corpo_resposta"),
                        rs.getTimestamp("iniciada_em").toInstant(), rs.getTimestamp("expira_em").toInstant()))
                .optional();
    }

    public void concluir(String parceiroId, UUID chave, int status, String cabecalhosJson, String corpo) {
        jdbc.sql("""
                        UPDATE chave_idempotencia
                           SET estado = 'CONCLUIDA', status_resposta = ?, cabecalhos_resposta = CAST(? AS jsonb),
                               corpo_resposta = ?
                         WHERE parceiro_id = ? AND chave = ?""")
                .params(status, cabecalhosJson, corpo, parceiroId, chave)
                .update();
    }

    /** Frees a key whose request failed, expired or was abandoned, so the partner can try again with it. */
    public void liberar(String parceiroId, UUID chave, Instant iniciadaEm) {
        jdbc.sql("DELETE FROM chave_idempotencia WHERE parceiro_id = ? AND chave = ? AND iniciada_em = ?")
                .params(parceiroId, chave, Timestamp.from(iniciadaEm))
                .update();
    }

    public int apagarExpiradas(Instant agora) {
        return jdbc.sql("DELETE FROM chave_idempotencia WHERE expira_em <= ?").param(Timestamp.from(agora)).update();
    }
}
