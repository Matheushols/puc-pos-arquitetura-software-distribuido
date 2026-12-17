package br.pucminas.rotaviva.monitoramento.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;

/** Alerts and their life cycle (section 15.3): ABERTO, RECONHECIDO, RESOLVIDO. */
@Repository
public class AlertaRepository {

    public record NovoRegistro(int veiculoId, UUID cercaAreaId, TipoAlerta tipo, Severidade severidade,
            Instant instante, String descricao, long restanteJornadaS) {
    }

    private final JdbcClient jdbc;

    public AlertaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Alerta inserir(NovoRegistro novo) {
        return jdbc.sql("""
                INSERT INTO alerta (id, veiculo_id, cerca_area_id, tipo, severidade, status, instante, descricao,
                                    restante_jornada_s)
                VALUES (?, ?, ?, ?, ?, 'ABERTO', ?, ?, ?) RETURNING *""")
                .params(UUID.randomUUID(), novo.veiculoId(), novo.cercaAreaId(), novo.tipo().name(),
                        novo.severidade().name(), Timestamp.from(novo.instante()), novo.descricao(),
                        novo.restanteJornadaS())
                .query(AlertaRepository::alerta).single();
    }

    /** Resolves the vehicle's open or acknowledged alerts of these types: the situation went back to normal. */
    public List<Alerta> resolver(int veiculoId, Collection<TipoAlerta> tipos, Instant quando) {
        return jdbc.sql("""
                UPDATE alerta SET status = 'RESOLVIDO', resolvido_em = ?
                WHERE veiculo_id = ? AND status <> 'RESOLVIDO' AND tipo = ANY (?) RETURNING *""")
                .params(Timestamp.from(quando), veiculoId, tipos.stream().map(Enum::name).toArray(String[]::new))
                .query(AlertaRepository::alerta).list();
    }

    public List<Alerta> resolverDaArea(int veiculoId, UUID areaId, Instant quando) {
        return jdbc.sql("""
                UPDATE alerta SET status = 'RESOLVIDO', resolvido_em = ?
                WHERE veiculo_id = ? AND cerca_area_id = ? AND status <> 'RESOLVIDO' RETURNING *""")
                .params(Timestamp.from(quando), veiculoId, areaId)
                .query(AlertaRepository::alerta).list();
    }

    public Optional<Alerta> porId(UUID id) {
        return jdbc.sql("SELECT * FROM alerta WHERE id = ?").param(id).query(AlertaRepository::alerta).optional();
    }

    public Alerta reconhecer(UUID id, String quem, Instant quando) {
        return jdbc.sql("""
                UPDATE alerta SET status = 'RECONHECIDO', reconhecido_por = ?, reconhecido_em = ?
                WHERE id = ? AND status = 'ABERTO' RETURNING *""")
                .params(quem, Timestamp.from(quando), id)
                .query(AlertaRepository::alerta).optional()
                .orElseGet(() -> porId(id).orElseThrow());
    }

    /** Alerts not yet resolved, of one vehicle or of the whole fleet (zero), oldest first. */
    public List<Alerta> naoResolvidos(int veiculoId) {
        String filtro = veiculoId == 0 ? "" : " AND veiculo_id = " + veiculoId;
        return jdbc.sql("SELECT * FROM alerta WHERE status <> 'RESOLVIDO'" + filtro + " ORDER BY instante")
                .query(AlertaRepository::alerta).list();
    }

    private static Alerta alerta(ResultSet linha, int n) throws SQLException {
        return Alerta.newBuilder()
                .setId(linha.getString("id"))
                .setVeiculoId(linha.getInt("veiculo_id"))
                .setTipo(TipoAlerta.valueOf(linha.getString("tipo")))
                .setSeveridade(Severidade.valueOf(linha.getString("severidade")))
                .setInstanteMs(linha.getTimestamp("instante").toInstant().toEpochMilli())
                .setDescricao(linha.getString("descricao"))
                .setStatus(StatusAlerta.valueOf(linha.getString("status")))
                .setReconhecidoPor(Optional.ofNullable(linha.getString("reconhecido_por")).orElse(""))
                .setRestanteJornadaS(linha.getInt("restante_jornada_s"))
                .build();
    }
}
