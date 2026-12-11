package br.pucminas.aval.solicitacoes.persistencia;

import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.solicitacoes.dominio.Pedido;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioPedidos {

    private static final RowMapper<Pedido> PEDIDO = (linha, i) -> new Pedido(
            linha.getObject("id", UUID.class),
            linha.getString("cpf_hash"),
            linha.getBigDecimal("valor"),
            linha.getInt("prazo"),
            linha.getString("workflow_id"),
            linha.getString("run_id"),
            Situacao.valueOf(linha.getString("situacao_resumo")),
            linha.getBoolean("finalizado"),
            linha.getTimestamp("criado_em").toInstant());

    private final JdbcClient banco;

    public RepositorioPedidos(JdbcClient banco) {
        this.banco = banco;
    }

    public Optional<Pedido> porId(UUID id) {
        return banco.sql("SELECT * FROM pedido WHERE id = :id").param("id", id).query(PEDIDO).optional();
    }

    public Optional<Pedido> ativoDoCpf(String cpfHash) {
        return banco.sql("SELECT * FROM pedido WHERE cpf_hash = :cpf AND NOT finalizado")
                .param("cpf", cpfHash).query(PEDIDO).optional();
    }

    /** The partial unique index refuses a second open request for the same CPF (RN02). */
    public void inserir(Pedido pedido) {
        banco.sql("""
                        INSERT INTO pedido (id, cpf_hash, valor, prazo, workflow_id, situacao_resumo, finalizado,
                            criado_em, atualizado_em)
                        VALUES (:id, :cpf, :valor, :prazo, :workflow, :situacao, false, :agora, :agora)""")
                .param("id", pedido.id())
                .param("cpf", pedido.cpfHash())
                .param("valor", pedido.valor())
                .param("prazo", pedido.prazoMeses())
                .param("workflow", pedido.workflowId())
                .param("situacao", pedido.situacaoResumo().name())
                .param("agora", Timestamp.from(pedido.criadoEm()))
                .update();
    }

    public void registrarExecucao(UUID id, String runId) {
        banco.sql("UPDATE pedido SET run_id = :run WHERE id = :id").param("run", runId).param("id", id).update();
    }

    public void atualizarSituacao(UUID id, Situacao situacao, Instant agora) {
        banco.sql("""
                        UPDATE pedido SET situacao_resumo = :situacao, finalizado = :finalizado, atualizado_em = :agora
                        WHERE id = :id""")
                .param("situacao", situacao.name())
                .param("finalizado", situacao.finalizada())
                .param("agora", Timestamp.from(agora))
                .param("id", id)
                .update();
    }
}
