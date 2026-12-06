package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A bill to receive or to pay (RF03). */
@Entity
@Table(name = "titulo")
public class Titulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contato_id")
    private Contato contato;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoTitulo tipo;

    @Column(nullable = false, length = 200)
    private String descricao;

    @Column(nullable = false, length = 80)
    private String categoria;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate vencimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusTitulo status = StatusTitulo.ABERTO;

    @Column(name = "data_pagamento")
    private LocalDate dataPagamento;

    @Version
    private long versao;

    protected Titulo() {
    }

    public Titulo(Contato contato, TipoTitulo tipo, String descricao, String categoria, BigDecimal valor,
                  LocalDate vencimento) {
        this.contato = contato;
        this.tipo = tipo;
        this.descricao = descricao;
        this.categoria = categoria;
        this.valor = valor;
        this.vencimento = vencimento;
    }

    /** RN22: settled on the date of the bank entry. */
    void baixar(LocalDate data) {
        if (status != StatusTitulo.ABERTO) {
            throw new TituloJaBaixadoException(id);
        }
        status = StatusTitulo.BAIXADO;
        dataPagamento = data;
    }

    void reabrir() {
        status = StatusTitulo.ABERTO;
        dataPagamento = null;
    }

    public boolean estaAberto() {
        return status == StatusTitulo.ABERTO;
    }

    /** RN20: still open and untouched since the snapshot the reconciler used. */
    public boolean continuaAbertoDesde(long versaoDaFotografia) {
        return estaAberto() && versao == versaoDaFotografia;
    }

    public Long getId() {
        return id;
    }

    public Contato getContato() {
        return contato;
    }

    public TipoTitulo getTipo() {
        return tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getCategoria() {
        return categoria;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public StatusTitulo getStatus() {
        return status;
    }

    public LocalDate getDataPagamento() {
        return dataPagamento;
    }

    public long getVersao() {
        return versao;
    }
}
