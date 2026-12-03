package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "cupom")
public class Cupom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30, unique = true)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoCupom tipo;

    @Column(precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(name = "valor_maximo_desconto", precision = 10, scale = 2)
    private BigDecimal valorMaximoDesconto;

    @Column(name = "pedido_minimo", nullable = false, precision = 10, scale = 2)
    private BigDecimal pedidoMinimo;

    @Column(name = "valido_ate", nullable = false)
    private Instant validoAte;

    @Column(name = "limite_usos", nullable = false)
    private int limiteUsos;

    @Column(name = "usos_realizados", nullable = false)
    private int usosRealizados;

    @Column(nullable = false)
    private boolean ativo = true;

    @Version
    @Column(nullable = false)
    private long versao;

    protected Cupom() {
    }

    public Cupom(String codigo, TipoCupom tipo, BigDecimal valor, BigDecimal valorMaximoDesconto,
                 BigDecimal pedidoMinimo, Instant validoAte, int limiteUsos) {
        this.codigo = codigo;
        this.tipo = tipo;
        this.valor = valor;
        this.valorMaximoDesconto = valorMaximoDesconto;
        this.pedidoMinimo = pedidoMinimo;
        this.validoAte = validoAte;
        this.limiteUsos = limiteUsos;
    }

    public void registrarUso() {
        this.usosRealizados++;
    }

    public void devolverUso() {
        this.usosRealizados = Math.max(0, usosRealizados - 1);
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public TipoCupom getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public BigDecimal getValorMaximoDesconto() {
        return valorMaximoDesconto;
    }

    public BigDecimal getPedidoMinimo() {
        return pedidoMinimo;
    }

    public Instant getValidoAte() {
        return validoAte;
    }

    public int getLimiteUsos() {
        return limiteUsos;
    }

    public int getUsosRealizados() {
        return usosRealizados;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public long getVersao() {
        return versao;
    }
}
