package br.pucminas.rotaviva.central.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.central.v1.NovaOrdem;
import br.pucminas.rotaviva.central.v1.Ordem;
import br.pucminas.rotaviva.central.v1.StatusOrdem;
import br.pucminas.rotaviva.central.v1.TipoOrdem;

@Repository
public class OrdemRepository {

    /** An order and the vehicle it was last delivered to (for the escalation alert). */
    public record OrdemGuardada(Ordem ordem, Integer veiculoId) {
    }

    private final JdbcClient jdbc;

    public OrdemRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Ordem criar(NovaOrdem nova, String autor, Instant quando) {
        return jdbc.sql("""
                INSERT INTO ordem (id, motorista_id, tipo, instrucao, status, criada_em, criada_por)
                VALUES (?, ?, ?, ?, 'PENDENTE', ?, ?) RETURNING *""")
                .params(UUID.randomUUID(), nova.getMotoristaId(), nova.getTipo().name(), nova.getInstrucao(),
                        Timestamp.from(quando), autor)
                .query(OrdemRepository::ordem).single();
    }

    /** One more send: ENTREGUE, attempt counted, to the vehicle of the open channel. */
    public Ordem registrarEnvio(UUID id, int veiculoId, Instant quando) {
        return jdbc.sql("""
                UPDATE ordem SET status = 'ENTREGUE', tentativas = tentativas + 1, enviada_em = ?, veiculo_id = ?
                WHERE id = ? RETURNING *""")
                .params(Timestamp.from(quando), veiculoId, id)
                .query(OrdemRepository::ordem).single();
    }

    /** RN12: the driver's PENDENTE orders, oldest first. */
    public List<Ordem> pendentes(long motoristaId) {
        return jdbc.sql("SELECT * FROM ordem WHERE motorista_id = ? AND status = 'PENDENTE' ORDER BY criada_em")
                .param(motoristaId).query(OrdemRepository::ordem).list();
    }

    public List<OrdemGuardada> entreguesSemConfirmacao() {
        return jdbc.sql("SELECT * FROM ordem WHERE status = 'ENTREGUE' ORDER BY criada_em")
                .query((linha, n) -> new OrdemGuardada(ordem(linha, n), (Integer) linha.getObject("veiculo_id")))
                .list();
    }

    /** Only the driver the order was sent to confirms it, and only while it is open. */
    public Optional<Ordem> confirmar(UUID id, long motoristaId, Instant quando) {
        return jdbc.sql("""
                UPDATE ordem SET status = 'CONFIRMADA', confirmada_em = ?
                WHERE id = ? AND motorista_id = ? AND status IN ('PENDENTE', 'ENTREGUE') RETURNING *""")
                .params(Timestamp.from(quando), id, motoristaId)
                .query(OrdemRepository::ordem).optional();
    }

    public void mudarStatus(UUID id, StatusOrdem status) {
        jdbc.sql("UPDATE ordem SET status = ? WHERE id = ?").params(status.name(), id).update();
    }

    public Optional<Ordem> porId(UUID id) {
        return jdbc.sql("SELECT * FROM ordem WHERE id = ?").param(id).query(OrdemRepository::ordem).optional();
    }

    private static Ordem ordem(ResultSet linha, int n) throws SQLException {
        Timestamp enviada = linha.getTimestamp("enviada_em");
        return Ordem.newBuilder()
                .setId(linha.getString("id"))
                .setMotoristaId(linha.getLong("motorista_id"))
                .setTipo(TipoOrdem.valueOf(linha.getString("tipo")))
                .setInstrucao(linha.getString("instrucao"))
                .setTentativa(linha.getInt("tentativas"))
                .setStatus(StatusOrdem.valueOf(linha.getString("status")))
                .setEnviadaMs(enviada == null ? 0 : enviada.toInstant().toEpochMilli())
                .build();
    }
}
