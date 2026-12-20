package br.pucminas.balcao.pedidos.dominio;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoTest {

    private static final ItemPedido ARTERIS = item("89.90", "0", ClasseDispensacao.RECEITA_SIMPLES);
    private static final ItemPedido PROTETOR = item("49.90", "0", ClasseDispensacao.LIVRE);

    @Test
    void exemploDaSecao18SemEComDesconto() {
        assertThat(pedido(ARTERIS, PROTETOR).total()).isEqualByComparingTo("139.80");
        ItemPedido comDesconto = item("89.90", "35", ClasseDispensacao.RECEITA_SIMPLES);
        assertThat(comDesconto.subtotal()).isEqualByComparingTo("58.44");
        assertThat(comDesconto.desconto()).isEqualByComparingTo("31.46");
        assertThat(pedido(comDesconto, PROTETOR).total()).isEqualByComparingTo("108.34");
    }

    @Test
    void t06ControleEspecialNaoEVendidoPeloApp() {
        assertThatThrownBy(() -> pedido(PROTETOR, item("24.30", "0", ClasseDispensacao.CONTROLE_ESPECIAL)))
                .isInstanceOf(VendaSomenteNoBalcaoException.class);
    }

    @Test
    void t07AntimicrobianoEPagoNaRetirada() {
        assertThat(pedido(PROTETOR, item("38.76", "0", ClasseDispensacao.ANTIMICROBIANO)).pagoNaRetirada()).isTrue();
        assertThat(pedido(ARTERIS, PROTETOR).pagoNaRetirada()).isFalse();
    }

    @Test
    void codigoDeRetiradaTemOFormatoDoBalcao() {
        assertThat(pedido(ARTERIS).codigoRetirada()).matches("[A-Z]\\d[A-Z]-\\d\\d");
    }

    @Test
    void oPedidoSoAndaParaFrente() {
        assertThat(StatusPedido.CRIADO.podeIrPara(StatusPedido.CONFIRMADO)).isTrue();
        assertThat(StatusPedido.CONFIRMADO.podeIrPara(StatusPedido.RESERVADO)).isFalse();
        assertThat(StatusPedido.CONCLUIDO.podeIrPara(StatusPedido.RETIRADO)).isFalse();
        assertThat(StatusPedido.CANCELADO.podeIrPara(StatusPedido.EXPIRADO)).isFalse();
    }

    private static Pedido pedido(ItemPedido... itens) {
        return Pedido.novo(UUID.randomUUID(), 12, List.of(itens), false, Instant.now());
    }

    private static ItemPedido item(String preco, String percentual, ClasseDispensacao classe) {
        return ItemPedido.comPercentual("sku", "nome", 1, new BigDecimal(preco), new BigDecimal(percentual), classe);
    }
}
