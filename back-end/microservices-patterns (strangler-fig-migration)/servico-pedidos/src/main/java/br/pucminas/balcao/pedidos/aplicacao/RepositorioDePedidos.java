package br.pucminas.balcao.pedidos.aplicacao;

import br.pucminas.balcao.pedidos.dominio.ClasseDispensacao;
import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDePedidos {

    private static final RowMapper<ItemPedido> ITEM = (linha, n) -> new ItemPedido(linha.getString("sku"),
            linha.getString("nome"), linha.getInt("quantidade"), linha.getBigDecimal("preco_unitario"),
            linha.getBigDecimal("desconto"), ClasseDispensacao.valueOf(linha.getString("classe")));

    private final JdbcTemplate jdbc;

    public RepositorioDePedidos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Pedido pedido, String chaveDeIdempotencia) {
        jdbc.update("""
                INSERT INTO pedido (id, codigo_retirada, cliente_id, chave_idempotencia, loja_id, total,
                                    desconto_pendente, status, criado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""", pedido.id(), pedido.codigoRetirada(), pedido.clienteId(),
                chaveDeIdempotencia, pedido.lojaId(), pedido.total(), pedido.descontoPendente(),
                pedido.status().name(), Timestamp.from(pedido.criadoEm()));
        pedido.itens().forEach(item -> jdbc.update("""
                INSERT INTO item_pedido (pedido_id, sku, nome, quantidade, preco_unitario, desconto, classe)
                VALUES (?, ?, ?, ?, ?, ?, ?)""", pedido.id(), item.sku(), item.nome(), item.quantidade(),
                item.precoUnitario(), item.desconto(), item.classe().name()));
    }

    public Optional<Pedido> buscar(UUID id) {
        return um("SELECT * FROM pedido WHERE id = ?", id);
    }

    public Optional<Pedido> travar(UUID id) {
        return um("SELECT * FROM pedido WHERE id = ? FOR UPDATE", id);
    }

    public Optional<Pedido> daChave(UUID cliente, String chave) {
        return um("SELECT * FROM pedido WHERE cliente_id = ? AND chave_idempotencia = ?", cliente, chave);
    }

    public List<Pedido> doCliente(UUID cliente) {
        return jdbc.query("SELECT * FROM pedido WHERE cliente_id = ? ORDER BY criado_em DESC LIMIT 20",
                (linha, n) -> pedido(linha), cliente);
    }

    public void mudarStatus(UUID id, StatusPedido status) {
        jdbc.update("UPDATE pedido SET status = ? WHERE id = ?", status.name(), id);
    }

    public void removerItem(UUID id, String sku) {
        jdbc.update("UPDATE item_pedido SET removido = true WHERE pedido_id = ? AND sku = ?", id, sku);
        jdbc.update("""
                UPDATE pedido SET total = (SELECT coalesce(sum((preco_unitario - desconto) * quantidade), 0)
                                             FROM item_pedido WHERE pedido_id = pedido.id AND NOT removido)
                 WHERE id = ?""", id);
    }

    public void definirPrazo(UUID id, Instant prazo) {
        jdbc.update("UPDATE pedido SET prazo_pronto = ? WHERE id = ?", Timestamp.from(prazo), id);
    }

    public void fechar(UUID id, BigDecimal valorFinal, boolean descontoPendente) {
        jdbc.update("UPDATE pedido SET valor_final = ?, desconto_pendente = ? WHERE id = ?",
                valorFinal, descontoPendente, id);
    }

    public void avisar(UUID id, String texto, Instant instante) {
        jdbc.update("INSERT INTO aviso (pedido_id, texto, instante) VALUES (?, ?, ?)", id, texto, Timestamp.from(instante));
    }

    public List<Aviso> avisos(UUID id) {
        return jdbc.query("SELECT * FROM aviso WHERE pedido_id = ? ORDER BY id", (linha, n) ->
                new Aviso(linha.getString("texto"), linha.getTimestamp("instante").toInstant()), id);
    }

    public record Aviso(String texto, Instant instante) {
    }

    public int paradosDesde(Instant limite) {
        return jdbc.queryForObject("SELECT count(*) FROM pedido WHERE status = 'CRIADO' AND criado_em < ?",
                Integer.class, Timestamp.from(limite));
    }

    /** Section 20: after the 5 fiscal years the sale stays, without the customer. */
    public int anonimizarAntigos() {
        return jdbc.update("""
                UPDATE pedido SET cliente_id = NULL, chave_idempotencia = NULL
                 WHERE cliente_id IS NOT NULL AND criado_em < now() - interval '5 years'""");
    }

    private Optional<Pedido> um(String sql, Object... parametros) {
        return jdbc.query(sql, (linha, n) -> pedido(linha), parametros).stream().findFirst();
    }

    private Pedido pedido(ResultSet linha) throws SQLException {
        UUID id = linha.getObject("id", UUID.class);
        Timestamp prazo = linha.getTimestamp("prazo_pronto");
        List<ItemPedido> itens =
                jdbc.query("SELECT * FROM item_pedido WHERE pedido_id = ? AND NOT removido ORDER BY sku", ITEM, id);
        return new Pedido(id, linha.getString("codigo_retirada"), linha.getObject("cliente_id", UUID.class),
                linha.getInt("loja_id"), itens, linha.getBoolean("desconto_pendente"),
                StatusPedido.valueOf(linha.getString("status")), linha.getBigDecimal("valor_final"),
                linha.getTimestamp("criado_em").toInstant(), prazo == null ? null : prazo.toInstant());
    }
}
