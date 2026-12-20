package br.pucminas.balcao.lojas.separacao;

import java.math.BigDecimal;

/** The store cannot go on with the order as it is. The type tells the tablet what is missing. */
public class RetiradaRecusadaException extends RuntimeException {

    private final String tipo;
    private final BigDecimal valor;

    public RetiradaRecusadaException(String tipo, String mensagem) {
        this(tipo, mensagem, null);
    }

    public RetiradaRecusadaException(String tipo, String mensagem, BigDecimal valor) {
        super(mensagem);
        this.tipo = tipo;
        this.valor = valor;
    }

    public String tipo() {
        return tipo;
    }

    public BigDecimal valor() {
        return valor;
    }
}
