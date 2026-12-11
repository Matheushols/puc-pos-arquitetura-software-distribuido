package br.pucminas.aval.credito.persistencia;

import br.pucminas.aval.credito.dominio.AnaliseManual;
import br.pucminas.aval.credito.dominio.StatusAnalise;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioAnalises {

    private static final RowMapper<AnaliseManual> ANALISE = (linha, i) -> new AnaliseManual(
            linha.getObject("id", UUID.class),
            linha.getObject("pedido_id", UUID.class),
            linha.getString("cpf_hash"),
            linha.getBigDecimal("valor"),
            linha.getBigDecimal("renda"),
            linha.getString("motivo"),
            StatusAnalise.valueOf(linha.getString("status")),
            linha.getString("analista"),
            linha.getString("parecer"),
            linha.getTimestamp("aberta_em").toInstant(),
            linha.getTimestamp("decidida_em") == null ? null : linha.getTimestamp("decidida_em").toInstant());

    private final JdbcClient banco;

    public RepositorioAnalises(JdbcClient banco) {
        this.banco = banco;
    }

    /** One analysis per request: opening it again returns the one already open. */
    public AnaliseManual abrir(AnaliseManual nova) {
        banco.sql("""
                        INSERT INTO analise_manual (id, pedido_id, cpf_hash, valor, renda, motivo, status, aberta_em)
                        VALUES (:id, :pedido, :cpf, :valor, :renda, :motivo, 'PENDENTE', :aberta)
                        ON CONFLICT (pedido_id) DO NOTHING""")
                .param("id", nova.id())
                .param("pedido", nova.pedidoId())
                .param("cpf", nova.cpfHash())
                .param("valor", nova.valor())
                .param("renda", nova.renda())
                .param("motivo", nova.motivo())
                .param("aberta", Timestamp.from(nova.abertaEm()))
                .update();
        return doPedido(nova.pedidoId()).orElseThrow();
    }

    public Optional<AnaliseManual> doPedido(UUID pedidoId) {
        return banco.sql("SELECT * FROM analise_manual WHERE pedido_id = :pedido")
                .param("pedido", pedidoId).query(ANALISE).optional();
    }

    public List<AnaliseManual> comStatus(StatusAnalise status) {
        return banco.sql("SELECT * FROM analise_manual WHERE status = :status ORDER BY aberta_em")
                .param("status", status.name()).query(ANALISE).list();
    }

    /** Only a pending analysis changes; returns false when someone else got there first. */
    public boolean concluir(UUID pedidoId, StatusAnalise status, String analista, String parecer, Instant quando) {
        return banco.sql("""
                        UPDATE analise_manual SET status = :status, analista = :analista, parecer = :parecer,
                            decidida_em = :quando
                        WHERE pedido_id = :pedido AND status = 'PENDENTE'""")
                .param("status", status.name())
                .param("analista", analista)
                .param("parecer", parecer)
                .param("quando", Timestamp.from(quando))
                .param("pedido", pedidoId)
                .update() == 1;
    }
}
