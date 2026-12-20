package br.pucminas.balcao.pagamentos.aplicacao;

import br.pucminas.balcao.pagamentos.dominio.Pagamento;
import br.pucminas.balcao.pagamentos.dominio.StatusPagamento;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RepositorioDePagamentos {

    private final JdbcTemplate jdbc;

    public RepositorioDePagamentos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void inserir(Pagamento pagamento) {
        jdbc.update("""
                INSERT INTO pagamento (pedido_id, cartao, cliente_ref, desconto_pendente, pago_na_retirada, status)
                VALUES (?, ?, ?, ?, ?, ?)""", pagamento.pedidoId(), pagamento.cartao(), pagamento.clienteRef(),
                pagamento.descontoPendente(), pagamento.pagoNaRetirada(), pagamento.status().name());
        pagamento.itens().forEach(item -> jdbc.update("""
                INSERT INTO item_pagamento (pedido_id, sku, quantidade, preco_unitario, desconto)
                VALUES (?, ?, ?, ?, ?)""", pagamento.pedidoId(), item.sku(), item.quantidade(), item.precoUnitario(),
                item.desconto()));
    }

    public Optional<Pagamento> buscar(UUID pedidoId) {
        return jdbc.query("SELECT * FROM pagamento WHERE pedido_id = ?", (linha, n) -> new Pagamento(pedidoId,
                linha.getString("cartao"), linha.getString("cliente_ref"), linha.getBoolean("desconto_pendente"),
                linha.getBoolean("pago_na_retirada"), linha.getString("id_transacao_externa"),
                linha.getBigDecimal("autorizado"), linha.getBigDecimal("capturado"),
                StatusPagamento.valueOf(linha.getString("status")), itens(pedidoId)), pedidoId).stream().findFirst();
    }

    private List<Pagamento.Item> itens(UUID pedidoId) {
        return jdbc.query("SELECT * FROM item_pagamento WHERE pedido_id = ? AND NOT removido ORDER BY sku",
                (linha, n) -> new Pagamento.Item(linha.getString("sku"), linha.getInt("quantidade"),
                        linha.getBigDecimal("preco_unitario"), linha.getBigDecimal("desconto")), pedidoId);
    }

    /** The items left in the payment, with their discounts. */
    public void salvarItens(Pagamento pagamento) {
        jdbc.update("UPDATE item_pagamento SET removido = NOT (sku = ANY (?)) WHERE pedido_id = ?",
                pagamento.skus().toArray(String[]::new), pagamento.pedidoId());
        pagamento.itens().forEach(item -> jdbc.update(
                "UPDATE item_pagamento SET desconto = ? WHERE pedido_id = ? AND sku = ?",
                item.desconto(), pagamento.pedidoId(), item.sku()));
        jdbc.update("UPDATE pagamento SET desconto_pendente = ? WHERE pedido_id = ?",
                pagamento.descontoPendente(), pagamento.pedidoId());
    }

    public void mudarStatus(UUID pedidoId, StatusPagamento status) {
        jdbc.update("UPDATE pagamento SET status = ? WHERE pedido_id = ?", status.name(), pedidoId);
    }

    public void autorizar(UUID pedidoId, String transacaoExterna, BigDecimal valor) {
        jdbc.update("""
                UPDATE pagamento SET status = 'PRE_AUTORIZADO', id_transacao_externa = ?, autorizado = ?
                 WHERE pedido_id = ?""", transacaoExterna, valor, pedidoId);
    }

    public void ajustarAutorizado(UUID pedidoId, BigDecimal valor) {
        jdbc.update("UPDATE pagamento SET autorizado = ? WHERE pedido_id = ?", valor, pedidoId);
    }

    public void capturar(UUID pedidoId, BigDecimal valor) {
        jdbc.update("UPDATE pagamento SET status = 'CAPTURADO', capturado = ? WHERE pedido_id = ?", valor, pedidoId);
    }

    /** Section 11.4: a compensation is a new movement, never the removal of an old one. */
    public void registrar(UUID pedidoId, String tipo, BigDecimal valor) {
        jdbc.update("INSERT INTO movimento_pagamento (pedido_id, tipo, valor) VALUES (?, ?, ?)", pedidoId, tipo, valor);
    }
}
