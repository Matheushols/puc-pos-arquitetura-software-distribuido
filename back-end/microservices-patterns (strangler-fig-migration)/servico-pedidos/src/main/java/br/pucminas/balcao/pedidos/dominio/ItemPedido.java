package br.pucminas.balcao.pedidos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The price is frozen when the order is made (section 10.2). The discount is per unit. */
public record ItemPedido(String sku, String nome, int quantidade, BigDecimal precoUnitario, BigDecimal desconto,
                         ClasseDispensacao classe) {

    public static ItemPedido comPercentual(String sku, String nome, int quantidade, BigDecimal preco,
                                           BigDecimal percentual, ClasseDispensacao classe) {
        BigDecimal comDesconto = preco.subtract(preco.multiply(percentual).movePointLeft(2))
                .setScale(2, RoundingMode.HALF_UP);
        return new ItemPedido(sku, nome, quantidade, preco, preco.subtract(comDesconto), classe);
    }

    public BigDecimal subtotal() {
        return precoUnitario.subtract(desconto).multiply(BigDecimal.valueOf(quantidade));
    }
}
