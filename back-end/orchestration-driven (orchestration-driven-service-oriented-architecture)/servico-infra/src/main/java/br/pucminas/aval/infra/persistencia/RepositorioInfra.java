package br.pucminas.aval.infra.persistencia;

import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Both tables only grow; the idempotency key makes a retried activity write once. */
@Repository
public class RepositorioInfra {

    private final JdbcClient banco;

    public RepositorioInfra(JdbcClient banco) {
        this.banco = banco;
    }

    /** True when it is new: only then the message goes out. */
    public boolean registrarNotificacao(Notificacao notificacao, String canal, String idempotencia, Instant agora) {
        return banco.sql("""
                        INSERT INTO notificacao (id, cliente_id, pedido_id, canal, mensagem, chave_idempotencia, enviada_em)
                        VALUES (:id, :cliente, :pedido, :canal, :mensagem, :chave, :agora)
                        ON CONFLICT (chave_idempotencia) DO NOTHING""")
                .param("id", UUID.randomUUID())
                .param("cliente", notificacao.clienteId())
                .param("pedido", notificacao.pedidoId())
                .param("canal", canal)
                .param("mensagem", notificacao.mensagem())
                .param("chave", idempotencia)
                .param("agora", Timestamp.from(agora))
                .update() == 1;
    }

    public void registrarAuditoria(RegistroAuditoria registro, String idempotencia, Instant agora) {
        banco.sql("""
                        INSERT INTO auditoria (pedido_id, passo, detalhe, ator, chave_idempotencia, ocorrido_em)
                        VALUES (:pedido, :passo, :detalhe, :ator, :chave, :agora)
                        ON CONFLICT (chave_idempotencia) DO NOTHING""")
                .param("pedido", registro.pedidoId())
                .param("passo", registro.passo())
                .param("detalhe", registro.detalhe())
                .param("ator", registro.ator())
                .param("chave", idempotencia)
                .param("agora", Timestamp.from(agora))
                .update();
    }

    public List<Linha> auditoriaDo(UUID pedidoId) {
        return banco.sql("SELECT passo, detalhe, ator, ocorrido_em FROM auditoria WHERE pedido_id = :p ORDER BY id")
                .param("p", pedidoId)
                .query((r, i) -> new Linha(r.getString("passo"), r.getString("detalhe"), r.getString("ator"),
                        r.getTimestamp("ocorrido_em").toInstant()))
                .list();
    }

    public List<NotificacaoEnviada> notificacoesDo(UUID pedidoId) {
        return banco.sql("SELECT canal, mensagem, enviada_em FROM notificacao WHERE pedido_id = :p ORDER BY enviada_em")
                .param("p", pedidoId)
                .query((r, i) -> new NotificacaoEnviada(r.getString("canal"), r.getString("mensagem"),
                        r.getTimestamp("enviada_em").toInstant()))
                .list();
    }

    /** One line of the audit trail, as the panel shows it. */
    public record Linha(String passo, String detalhe, String ator, Instant quando) {
    }

    /** One message sent to the customer. */
    public record NotificacaoEnviada(String canal, String mensagem, Instant enviadaEm) {
    }
}
