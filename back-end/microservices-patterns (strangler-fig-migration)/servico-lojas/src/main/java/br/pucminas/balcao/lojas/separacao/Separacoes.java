package br.pucminas.balcao.lojas.separacao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class Separacoes {

    private final JdbcTemplate jdbc;

    Separacoes(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Separacao nova) {
        jdbc.update("""
                INSERT INTO separacao (pedido_id, loja_id, codigo_retirada, cliente_nome, autorizado,
                                       desconto_pendente, pago_na_retirada, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""", nova.pedidoId(), nova.lojaId(), nova.codigoRetirada(),
                nova.clienteNome(), nova.autorizado(), nova.descontoPendente(), nova.pagoNaRetirada(), nova.status().name());
        nova.itens().forEach(item -> jdbc.update(
                "INSERT INTO item_separacao (pedido_id, sku, nome, quantidade, classe) VALUES (?, ?, ?, ?, ?)",
                nova.pedidoId(), item.sku(), item.nome(), item.quantidade(), item.classe()));
    }

    public Optional<Separacao> buscar(UUID pedidoId) {
        return jdbc.query("SELECT * FROM separacao WHERE pedido_id = ?", (linha, n) -> separacao(linha), pedidoId)
                .stream().findFirst();
    }

    public Optional<Separacao> travar(UUID pedidoId) {
        return jdbc.query("SELECT * FROM separacao WHERE pedido_id = ? FOR UPDATE", (linha, n) -> separacao(linha), pedidoId)
                .stream().findFirst();
    }

    /** The orders at risk first (section 10.4), then the ones closest to their deadline. */
    public List<Separacao> daLoja(int lojaId, StatusSeparacao status) {
        return jdbc.query("""
                SELECT * FROM separacao WHERE loja_id = ? AND status = ?
                 ORDER BY prioritaria DESC, prazo LIMIT 100""", (linha, n) -> separacao(linha), lojaId, status.name());
    }

    public List<UUID> travarProntasAntesDe(Instant limite) {
        return jdbc.queryForList("""
                SELECT pedido_id FROM separacao WHERE status = 'PRONTA' AND pronta_em < ?
                 ORDER BY pronta_em LIMIT 100 FOR UPDATE SKIP LOCKED""", UUID.class, Timestamp.from(limite));
    }

    public void receber(UUID pedidoId, Instant agora, Instant prazo, String traceparent) {
        jdbc.update("""
                UPDATE separacao SET status = 'A_SEPARAR', recebida_em = ?, prazo = ?, traceparent = ?
                 WHERE pedido_id = ?""", Timestamp.from(agora), Timestamp.from(prazo), traceparent, pedidoId);
    }

    public void mudarStatus(UUID pedidoId, StatusSeparacao status) {
        jdbc.update("UPDATE separacao SET status = ? WHERE pedido_id = ?", status.name(), pedidoId);
    }

    public void marcarPronta(UUID pedidoId, Instant agora) {
        jdbc.update("UPDATE separacao SET status = 'PRONTA', pronta_em = ? WHERE pedido_id = ?",
                Timestamp.from(agora), pedidoId);
    }

    public void marcarRetirada(UUID pedidoId, Instant agora, String crf, boolean receitaRetida) {
        jdbc.update("""
                UPDATE separacao SET status = 'RETIRADA', retirada_em = ?, farmaceutico_crf = ?, receita_retida = ?
                 WHERE pedido_id = ?""", Timestamp.from(agora), crf, receitaRetida, pedidoId);
    }

    public void priorizar(UUID pedidoId) {
        jdbc.update("UPDATE separacao SET prioritaria = true WHERE pedido_id = ?", pedidoId);
    }

    public void tirarItens(UUID pedidoId, Collection<String> skus, String situacao) {
        jdbc.update("UPDATE item_separacao SET situacao = ? WHERE pedido_id = ? AND sku = ANY (?)",
                situacao, pedidoId, skus.toArray(String[]::new));
    }

    private Separacao separacao(ResultSet linha) throws SQLException {
        UUID id = linha.getObject("pedido_id", UUID.class);
        List<Separacao.Item> itens = jdbc.query("""
                SELECT * FROM item_separacao WHERE pedido_id = ? AND situacao = 'NO_PEDIDO' ORDER BY nome""",
                (item, n) -> new Separacao.Item(item.getString("sku"), item.getString("nome"),
                        item.getInt("quantidade"), item.getString("classe")), id);
        return new Separacao(id, linha.getInt("loja_id"), linha.getString("codigo_retirada"),
                linha.getString("cliente_nome"), linha.getString("autorizado"), linha.getBoolean("desconto_pendente"),
                linha.getBoolean("pago_na_retirada"), StatusSeparacao.valueOf(linha.getString("status")),
                linha.getBoolean("prioritaria"), instante(linha, "recebida_em"), instante(linha, "prazo"),
                instante(linha, "pronta_em"), linha.getString("traceparent"), itens);
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        Timestamp valor = linha.getTimestamp(coluna);
        return valor == null ? null : valor.toInstant();
    }
}
