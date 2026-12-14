package br.pucminas.chave.anuncios.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

public class ValorPedidoInvalido extends ExcecaoDeDominio {

    public ValorPedidoInvalido() {
        super(Natureza.REGRA_VIOLADA, "O valor pedido precisa ser positivo");
    }
}
