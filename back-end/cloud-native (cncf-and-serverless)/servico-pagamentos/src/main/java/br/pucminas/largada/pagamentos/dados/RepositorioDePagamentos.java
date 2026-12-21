package br.pucminas.largada.pagamentos.dados;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDePagamentos {

    private static final RowMapper<Pagamento> LINHA = (l, n) -> new Pagamento(l.getObject("inscricao_id", UUID.class),
            l.getString("id_externo"), l.getBigDecimal("valor"), l.getString("meio"), l.getString("qr_code"),
            Pagamento.Status.valueOf(l.getString("status")));

    private final JdbcTemplate jdbc;

    RepositorioDePagamentos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Two replicas creating the same charge keep the first one. */
    public void inserir(Pagamento pagamento) {
        jdbc.update("""
                INSERT INTO pagamento (inscricao_id, id_externo, valor, meio, qr_code, status) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (inscricao_id) DO NOTHING""", pagamento.inscricaoId(), pagamento.idExterno(),
                pagamento.valor(), pagamento.meio(), pagamento.qrCode(), pagamento.status().name());
    }

    public Optional<Pagamento> daInscricao(UUID inscricaoId) {
        return jdbc.query("SELECT * FROM pagamento WHERE inscricao_id = ?", LINHA, inscricaoId).stream().findFirst();
    }

    public Optional<Pagamento> doGateway(String idExterno) {
        return jdbc.query("SELECT * FROM pagamento WHERE id_externo = ?", LINHA, idExterno).stream().findFirst();
    }

    /** Only forward: a paid charge does not go back to pending, and a refund is final. */
    public void marcar(UUID inscricaoId, Pagamento.Status status) {
        jdbc.update("""
                UPDATE pagamento SET status = ?, atualizado_em = now()
                 WHERE inscricao_id = ? AND (status = 'PENDENTE' OR ? = 'ESTORNADO')""", status.name(), inscricaoId, status.name());
    }
}
