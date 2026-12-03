package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class CondicoesEntrega {

    @Column(name = "raio_entrega_km", nullable = false, precision = 5, scale = 2)
    private BigDecimal raioEntregaKm;

    @Column(name = "pedido_minimo", nullable = false, precision = 10, scale = 2)
    private BigDecimal pedidoMinimo;

    @Column(name = "taxa_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal taxaBase;

    @Column(name = "valor_por_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorPorKm;

    protected CondicoesEntrega() {
    }

    public CondicoesEntrega(BigDecimal raioEntregaKm, BigDecimal pedidoMinimo,
                            BigDecimal taxaBase, BigDecimal valorPorKm) {
        this.raioEntregaKm = raioEntregaKm;
        this.pedidoMinimo = pedidoMinimo;
        this.taxaBase = taxaBase;
        this.valorPorKm = valorPorKm;
    }

    public BigDecimal getRaioEntregaKm() {
        return raioEntregaKm;
    }

    public BigDecimal getPedidoMinimo() {
        return pedidoMinimo;
    }

    public BigDecimal getTaxaBase() {
        return taxaBase;
    }

    public BigDecimal getValorPorKm() {
        return valorPorKm;
    }
}
