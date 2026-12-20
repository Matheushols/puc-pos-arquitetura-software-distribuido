package br.pucminas.balcao.monolito;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The till and the back office of the stores. They talk straight to the monolith, so the gateway never exposes
 * these paths (section 8.4).
 */
@RestController
class PdvDeTeste {

    private static final Logger LOG = LoggerFactory.getLogger(PdvDeTeste.class);

    private final JdbcTemplate jdbc;
    private final Estoque estoque;
    private final PbmDoCaixa pbm;

    PdvDeTeste(JdbcTemplate jdbc, Estoque estoque, PbmDoCaixa pbm) {
        this.jdbc = jdbc;
        this.estoque = estoque;
        this.pbm = pbm;
    }

    record Venda(int loja, String sku, int qtd, String cpf) {
    }

    /**
     * The legacy sin of section 12.1 is still here: the PBM is called inside the transaction of the sale. Stage 5
     * only gave it a time limit, the smallest change the old code accepts.
     */
    @PostMapping("/pdv-teste/venda")
    @Transactional
    public Map<String, Object> vender(@RequestBody Venda venda) {
        if (venda.qtd() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantidade inválida.");
        }
        estoque.baixar(venda.loja(), venda.sku(), venda.qtd());
        BigDecimal percentual = venda.cpf() == null ? BigDecimal.ZERO : pbm.desconto(venda.cpf(), venda.sku());
        BigDecimal preco = precoDeVenda(venda.sku());
        BigDecimal unitario = preco.subtract(preco.multiply(percentual).movePointLeft(2))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = unitario.multiply(BigDecimal.valueOf(venda.qtd()));
        jdbc.update("INSERT INTO venda_pdv (cd_loja, cd_ean, qt_vendida, vl_total, nr_cpf) VALUES (?, ?, ?, ?, ?)",
                venda.loja(), venda.sku(), venda.qtd(), total, venda.cpf());
        return Map.of("total", total, "descontoPercentual", percentual);
    }

    /** Pickup of an order that was born in the monolith: it also ends here (section 8.2). */
    @PostMapping("/pdv-teste/retirada-web/{pedido}")
    @Transactional
    public Map<String, Object> retirarPedidoDoSite(@PathVariable long pedido) {
        List<Integer> loja = jdbc.queryForList("""
                UPDATE pedido_web SET st_pedido = 'RETIRADO' WHERE cd_pedido = ? AND st_pedido = 'CONFIRMADO'
                RETURNING cd_loja""", Integer.class, pedido);
        if (loja.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pedido não está aguardando retirada.");
        }
        for (Map<String, Object> item : jdbc.queryForList(
                "SELECT cd_ean, qt_item FROM item_pedido_web WHERE cd_pedido = ?", pedido)) {
            String ean = (String) item.get("cd_ean");
            int unidades = (Integer) item.get("qt_item");
            estoque.liberarReservaDoSite(loja.getFirst(), ean, unidades);
            estoque.baixar(loja.getFirst(), ean, unidades);
        }
        return Map.of("pedido", pedido, "status", "RETIRADO");
    }

    record Preco(BigDecimal preco) {
    }

    @PutMapping("/retaguarda-teste/produtos/{ean}/preco")
    public void mudarPreco(@PathVariable String ean, @RequestBody Preco preco) {
        jdbc.update("UPDATE preco SET vl_preco = ? WHERE cd_ean = ?", preco.preco(), ean);
    }

    record Retirada(UUID pedidoId, int loja, List<Item> itens) {
        record Item(String sku, int quantidade) {
        }
    }

    /** Section 18.6: the physical exit of an order of the new services. Repeating it changes nothing. */
    @PostMapping("/integracao/retiradas")
    @Transactional
    public void registrarRetiradaDoApp(@RequestBody Retirada retirada) {
        int nova = jdbc.update("INSERT INTO retirada_app (id_pedido, cd_loja) VALUES (?, ?) ON CONFLICT DO NOTHING",
                retirada.pedidoId(), retirada.loja());
        if (nova == 0) {
            LOG.info("Retirada {} já registrada.", retirada.pedidoId());
            return;
        }
        retirada.itens().forEach(item -> estoque.baixar(retirada.loja(), item.sku(), item.quantidade()));
    }

    private BigDecimal precoDeVenda(String ean) {
        return RegrasAntigas.precoDeVenda(
                jdbc.queryForObject("SELECT vl_preco FROM preco WHERE cd_ean = ?", BigDecimal.class, ean));
    }
}
