package br.pucminas.balcao.estoque.comandos;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Balances and reservations in PostgreSQL. Whoever changes a balance holds its row lock. */
@Repository
public class Saldos {

    private static final RowMapper<SaldoLoja> SALDO = (linha, n) -> new SaldoLoja(linha.getString("sku"),
            linha.getInt("loja_id"), linha.getInt("fisico"), linha.getInt("reservado_app"),
            linha.getInt("reservado_legado"), linha.getInt("seguranca"), linha.getLong("versao_cdc"),
            linha.getLong("versao"));
    private static final RowMapper<Reserva> RESERVA = (linha, n) -> new Reserva(
            linha.getObject("pedido_id", UUID.class), linha.getString("sku"), linha.getInt("loja_id"),
            linha.getInt("quantidade"));

    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher eventos;

    public Saldos(JdbcTemplate jdbc, ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.eventos = eventos;
    }

    public Optional<SaldoLoja> travar(String sku, int lojaId) {
        return jdbc.query("SELECT * FROM saldo_loja WHERE sku = ? AND loja_id = ? FOR UPDATE", SALDO, sku, lojaId)
                .stream().findFirst();
    }

    public List<SaldoLoja> travarTodos(String sku) {
        return jdbc.query("SELECT * FROM saldo_loja WHERE sku = ? ORDER BY loja_id FOR UPDATE", SALDO, sku);
    }

    public SaldoLoja criarETravar(String sku, int lojaId) {
        jdbc.update("INSERT INTO saldo_loja (sku, loja_id) VALUES (?, ?) ON CONFLICT DO NOTHING", sku, lojaId);
        return travar(sku, lojaId).orElseThrow();
    }

    public void salvar(SaldoLoja saldo) {
        Long versao = jdbc.queryForObject("""
                UPDATE saldo_loja SET fisico = ?, reservado_app = ?, reservado_legado = ?, versao_cdc = ?,
                       versao = versao + 1, atualizado_em = clock_timestamp()
                 WHERE sku = ? AND loja_id = ? RETURNING versao""", Long.class, saldo.fisico(), saldo.reservadoApp(),
                saldo.reservadoLegado(), saldo.versaoCdc(), saldo.sku(), saldo.lojaId());
        eventos.publishEvent(new SaldoMudou(saldo.sku(), saldo.lojaId(), saldo.disponivelParaOApp(), versao));
    }

    /** The columns as the monolith wrote them, kept to translate again if the units per box change. */
    public void guardarQuantidadesDoLegado(String sku, int lojaId, BigDecimal atual, BigDecimal reservadaWeb) {
        jdbc.update("UPDATE saldo_loja SET qt_legado = ?, qt_web_legado = ? WHERE sku = ? AND loja_id = ?",
                atual, reservadaWeb, sku, lojaId);
    }

    public BigDecimal[] quantidadesDoLegado(String sku, int lojaId) {
        return jdbc.queryForObject("SELECT qt_legado, qt_web_legado FROM saldo_loja WHERE sku = ? AND loja_id = ?",
                (linha, n) -> new BigDecimal[] {linha.getBigDecimal(1), linha.getBigDecimal(2)}, sku, lojaId);
    }

    public void reservar(Reserva reserva) {
        jdbc.update("INSERT INTO reserva (pedido_id, sku, loja_id, quantidade, status) VALUES (?, ?, ?, ?, 'ATIVA')",
                reserva.pedidoId(), reserva.sku(), reserva.lojaId(), reserva.quantidade());
    }

    /** Always in the order of the SKU: two orders of the same products never wait for each other in a circle. */
    public List<Reserva> travarAtivas(UUID pedidoId) {
        return jdbc.query("SELECT * FROM reserva WHERE pedido_id = ? AND status = 'ATIVA' ORDER BY sku FOR UPDATE",
                RESERVA, pedidoId);
    }

    public List<Reserva> ativas(String sku, int lojaId) {
        return jdbc.query("SELECT * FROM reserva WHERE sku = ? AND loja_id = ? AND status = 'ATIVA' ORDER BY criada_em",
                RESERVA, sku, lojaId);
    }

    public void liberar(Reserva reserva) {
        jdbc.update("UPDATE reserva SET status = 'LIBERADA' WHERE pedido_id = ? AND sku = ?",
                reserva.pedidoId(), reserva.sku());
    }

    public void baixar(Reserva reserva) {
        jdbc.update("UPDATE reserva SET status = 'BAIXADA', saida_tentar_em = now() WHERE pedido_id = ? AND sku = ?",
                reserva.pedidoId(), reserva.sku());
    }

    public void prorrogarAte(UUID pedidoId, Instant limite) {
        jdbc.update("UPDATE reserva SET valida_ate = ? WHERE pedido_id = ? AND status = 'ATIVA'",
                Timestamp.from(limite), pedidoId);
    }

    /** Takes the oldest picked up order the monolith still has to write off, hidden from the others meanwhile. */
    public List<Reserva> proximaSaidaFisica() {
        List<UUID> pedido = jdbc.queryForList("""
                SELECT pedido_id FROM reserva WHERE saida_tentar_em <= now()
                 ORDER BY saida_tentar_em LIMIT 1 FOR UPDATE SKIP LOCKED""", UUID.class);
        if (pedido.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                UPDATE reserva SET saida_tentar_em = now() + interval '30 seconds'
                 WHERE pedido_id = ? AND saida_tentar_em IS NOT NULL RETURNING *""", RESERVA, pedido.getFirst());
    }

    /** Returns false when another instance has already confirmed it. */
    public boolean confirmarSaida(Reserva reserva) {
        return jdbc.update("""
                UPDATE reserva SET saida_tentar_em = NULL, saida_fisica_em = now()
                 WHERE pedido_id = ? AND sku = ? AND saida_tentar_em IS NOT NULL""",
                reserva.pedidoId(), reserva.sku()) == 1;
    }
}
