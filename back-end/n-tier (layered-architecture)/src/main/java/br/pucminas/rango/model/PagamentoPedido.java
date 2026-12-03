package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;

@Embeddable
public class PagamentoPedido {

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false, length = 20)
    private FormaPagamento forma;

    @Column(name = "troco_para", precision = 10, scale = 2)
    private BigDecimal trocoPara;

    protected PagamentoPedido() {
    }

    public PagamentoPedido(FormaPagamento forma, BigDecimal trocoPara) {
        this.forma = forma;
        this.trocoPara = trocoPara;
    }

    public FormaPagamento getForma() {
        return forma;
    }

    public BigDecimal getTrocoPara() {
        return trocoPara;
    }
}
