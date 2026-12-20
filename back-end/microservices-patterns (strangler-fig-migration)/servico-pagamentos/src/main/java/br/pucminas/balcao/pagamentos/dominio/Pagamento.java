package br.pucminas.balcao.pagamentos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Pagamento(UUID pedidoId, String cartao, String clienteRef, boolean descontoPendente,
                        boolean pagoNaRetirada, String transacaoExterna, BigDecimal autorizado, BigDecimal capturado,
                        StatusPagamento status, List<Item> itens) {

    public record Item(String sku, int quantidade, BigDecimal precoUnitario, BigDecimal desconto) {

        BigDecimal subtotal() {
            return precoUnitario.subtract(desconto).multiply(BigDecimal.valueOf(quantidade));
        }

        /** Section 18.6: the final price is the one rounded to the cent, so 35% off 89.90 is 58.44. */
        Item comPercentual(BigDecimal percentual) {
            BigDecimal comDesconto = precoUnitario.subtract(precoUnitario.multiply(percentual).movePointLeft(2))
                    .setScale(2, RoundingMode.HALF_UP);
            return new Item(sku, quantidade, precoUnitario, precoUnitario.subtract(comDesconto));
        }
    }

    public BigDecimal valor() {
        return itens.stream().map(Item::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<String> skus() {
        return itens.stream().map(Item::sku).toList();
    }

    public Pagamento somenteCom(Collection<String> skus) {
        return comItens(itens.stream().filter(item -> skus.contains(item.sku())).toList(), descontoPendente);
    }

    public Pagamento sem(Collection<String> skus) {
        return comItens(itens.stream().filter(item -> !skus.contains(item.sku())).toList(), descontoPendente);
    }

    /** RN12: the discount that was missing when the order was made. */
    public Pagamento comDescontos(Map<String, BigDecimal> percentuais) {
        return comItens(itens.stream().map(item -> percentuais.containsKey(item.sku())
                ? item.comPercentual(percentuais.get(item.sku())) : item).toList(), false);
    }

    private Pagamento comItens(List<Item> novos, boolean pendente) {
        return new Pagamento(pedidoId, cartao, clienteRef, pendente, pagoNaRetirada, transacaoExterna, autorizado,
                capturado, status, novos);
    }
}
