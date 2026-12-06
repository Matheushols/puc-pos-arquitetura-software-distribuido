package br.pucminas.lastro.dominio;

import java.math.BigDecimal;

/** Direction of a bank entry, and the directions a categorization rule applies to. */
public enum Sentido {
    CREDITO,
    DEBITO,
    AMBOS;

    public static Sentido doValor(BigDecimal valor) {
        return valor.signum() >= 0 ? CREDITO : DEBITO;
    }

    public boolean aceita(Sentido sentidoDoLancamento) {
        return this == AMBOS || this == sentidoDoLancamento;
    }

    /** Credits settle receivables and debits settle payables. */
    public boolean combinaCom(TipoTitulo tipo) {
        return (this == CREDITO && tipo == TipoTitulo.RECEBER) || (this == DEBITO && tipo == TipoTitulo.PAGAR);
    }
}
