package br.pucminas.balcao.pedidos.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Pedido(UUID id, String codigoRetirada, UUID clienteId, int lojaId, List<ItemPedido> itens,
                     boolean descontoPendente, StatusPedido status, BigDecimal valorFinal, Instant criadoEm,
                     Instant prazoPronto) {

    /** RN02: a controlled product is sold only over the counter. */
    public static Pedido novo(UUID clienteId, int lojaId, List<ItemPedido> itens, boolean descontoPendente, Instant agora) {
        List<String> soNoBalcao = itens.stream().filter(item -> item.classe() == ClasseDispensacao.CONTROLE_ESPECIAL)
                .map(ItemPedido::sku).toList();
        if (!soNoBalcao.isEmpty()) {
            throw new VendaSomenteNoBalcaoException(soNoBalcao);
        }
        return new Pedido(UUID.randomUUID(), CodigoDeRetirada.novo(), clienteId, lojaId, List.copyOf(itens),
                descontoPendente, StatusPedido.CRIADO, null, agora, null);
    }

    public BigDecimal total() {
        return itens.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** RN03: with an antimicrobial, the whole order is paid at the store, after the prescription is checked. */
    public boolean pagoNaRetirada() {
        return itens.stream().anyMatch(item -> item.classe() == ClasseDispensacao.ANTIMICROBIANO);
    }

    public boolean e(UUID cliente) {
        return cliente.equals(clienteId);
    }
}
