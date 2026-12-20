package br.pucminas.balcao.monolito;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The endpoints the strangler fig replaces, with the defects of section 1.1 (the search is a LIKE). They stay so a
 * route can go back to the monolith, and so stage 4 can split the orders by CPF.
 */
@RestController
class SiteAntigo {

    private static final String CAMINHO = "X-Caminho";
    private static final String LEGADO = "legado";

    private final JdbcTemplate jdbc;
    private final Estoque estoque;

    SiteAntigo(JdbcTemplate jdbc, Estoque estoque) {
        this.jdbc = jdbc;
        this.estoque = estoque;
    }

    @GetMapping("/api/busca")
    ResponseEntity<Map<String, Object>> buscar(@RequestParam String q) {
        List<Map<String, Object>> produtos = jdbc.query(
                "SELECT * FROM produto JOIN preco USING (cd_ean) WHERE ds_produto LIKE ? ORDER BY ds_produto LIMIT 50",
                (linha, n) -> produto(linha.getString("cd_ean"), linha.getString("ds_produto"),
                        linha.getBigDecimal("vl_preco"), linha.getString("tp_controle"), linha.getString("fl_receita")),
                "%" + q + "%");
        return doLegado(Map.of("total", produtos.size(), "produtos", produtos));
    }

    @GetMapping("/api/produtos/{ean}")
    ResponseEntity<Map<String, Object>> produto(@PathVariable String ean) {
        return doLegado(jdbc.query("SELECT * FROM produto JOIN preco USING (cd_ean) WHERE cd_ean = ?",
                        (linha, n) -> produto(ean, linha.getString("ds_produto"), linha.getBigDecimal("vl_preco"),
                                linha.getString("tp_controle"), linha.getString("fl_receita")), ean)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    @GetMapping("/api/disponibilidade/{ean}")
    ResponseEntity<Map<String, Object>> disponibilidade(@PathVariable String ean, @RequestParam double lat,
                                                        @RequestParam double lon) {
        List<Map<String, Object>> lojas = jdbc.queryForList("""
                SELECT * FROM (
                    SELECT cd_loja AS "lojaId", nm_loja AS nome, floor(qt_atual - qt_reservada_web)::int AS disponivel,
                           round((6371 * acos(least(1, sin(radians(?)) * sin(radians(vl_lat))
                                 + cos(radians(?)) * cos(radians(vl_lat)) * cos(radians(vl_lon) - radians(?)))))::numeric, 1)
                               AS "distanciaKm"
                      FROM estoque_loja JOIN loja USING (cd_loja) WHERE cd_ean = ?) proximas
                 WHERE "distanciaKm" <= 5 AND disponivel > 0
                 ORDER BY "distanciaKm"
                """, lat, lat, lon, ean);
        return doLegado(Map.of("sku", ean, "lojas", lojas));
    }

    record NovoPedido(int lojaId, List<Item> itens, String cartao) {
        record Item(String sku, int quantidade) {
        }
    }

    /** The old order: one transaction over everything, and the reservation in QT_RESERVADA_WEB (section 8.2). */
    @PostMapping("/api/app/pedidos")
    @Transactional
    public ResponseEntity<Map<String, Object>> criar(@RequestBody NovoPedido novo, @AuthenticationPrincipal Jwt cliente) {
        if (novo.itens() == null || novo.itens().isEmpty() || novo.itens().stream().anyMatch(i -> i.quantidade() <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pedido sem itens.");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (NovoPedido.Item item : novo.itens()) {
            total = total.add(precoParaOSite(item.sku()).multiply(BigDecimal.valueOf(item.quantidade())));
        }
        String codigo = "%06d".formatted(ThreadLocalRandom.current().nextInt(1_000_000));
        Long pedido = jdbc.queryForObject("""
                INSERT INTO pedido_web (id_usuario, cd_loja, cd_retirada, vl_total, st_pedido)
                VALUES (?, ?, ?, ?, 'CONFIRMADO') RETURNING cd_pedido""", Long.class,
                UUID.fromString(cliente.getSubject()), novo.lojaId(), codigo, total);
        for (NovoPedido.Item item : novo.itens()) {
            estoque.reservarParaOSite(novo.lojaId(), item.sku(), item.quantidade());
            jdbc.update("INSERT INTO item_pedido_web VALUES (?, ?, ?, ?)", pedido, item.sku(), item.quantidade(),
                    precoParaOSite(item.sku()));
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).header(CAMINHO, LEGADO)
                .body(pedido(pedido, codigo, "CONFIRMADO", total, novo.lojaId()));
    }

    @GetMapping("/api/app/pedidos")
    ResponseEntity<List<Map<String, Object>>> meusPedidos(@AuthenticationPrincipal Jwt cliente) {
        return doLegado(pedidos(cliente, "ORDER BY cd_pedido DESC LIMIT 50"));
    }

    @GetMapping("/api/app/pedidos/W-{pedido}")
    ResponseEntity<Map<String, Object>> pedido(@PathVariable long pedido, @AuthenticationPrincipal Jwt cliente) {
        return doLegado(pedidos(cliente, "AND cd_pedido = " + pedido).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    private List<Map<String, Object>> pedidos(Jwt cliente, String fim) {
        return jdbc.query("SELECT * FROM pedido_web WHERE id_usuario = ? " + fim, (linha, n) -> pedido(
                linha.getLong("cd_pedido"), linha.getString("cd_retirada"), linha.getString("st_pedido"),
                linha.getBigDecimal("vl_total"), linha.getInt("cd_loja")), UUID.fromString(cliente.getSubject()));
    }

    private BigDecimal precoParaOSite(String ean) {
        Map<String, Object> linha = jdbc.queryForList(
                        "SELECT vl_preco, tp_controle FROM produto JOIN preco USING (cd_ean) WHERE cd_ean = ?", ean)
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!RegrasAntigas.pagaNoSite((String) linha.get("tp_controle"))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Produto não é vendido pelo site.");
        }
        return RegrasAntigas.precoDeVenda((BigDecimal) linha.get("vl_preco"));
    }

    private static Map<String, Object> produto(String ean, String nome, BigDecimal preco, String controle, String receita) {
        return Map.of("sku", ean, "nome", nome, "preco", RegrasAntigas.precoDeVenda(preco),
                "vendivelPeloApp", RegrasAntigas.vendeNoSite(controle),
                "exigeReceita", RegrasAntigas.pedeReceita(controle, receita));
    }

    /** The W prefix keeps every request about this order on the old path, whatever the traffic split says. */
    private static Map<String, Object> pedido(long id, String codigo, String status, BigDecimal total, int loja) {
        return Map.of("id", "W-" + id, "codigoRetirada", codigo, "status", status, "total", total, "lojaId", loja);
    }

    private static <T> ResponseEntity<T> doLegado(T corpo) {
        return ResponseEntity.ok().header(CAMINHO, LEGADO).body(corpo);
    }
}
