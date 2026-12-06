package br.pucminas.despacha.nucleo.dominio;

import java.math.BigDecimal;

public record RegraFreteGratis(BigDecimal valorMinimo, ModalidadeGratis modalidade, boolean ativa) {

    public boolean valePara(BigDecimal valorPedido) {
        return ativa && valorPedido.compareTo(valorMinimo) >= 0;
    }
}
