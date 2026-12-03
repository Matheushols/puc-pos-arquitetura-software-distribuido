package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "restaurante")
public class Restaurante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 14, unique = true)
    private String cnpj;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoriaRestaurante categoria;

    @Embedded
    private Localizacao localizacao;

    @Embedded
    private CondicoesEntrega condicoesEntrega;

    @Embedded
    private Horario horario;

    @Column(nullable = false)
    private boolean pausado;

    @Column(name = "nota_media", nullable = false, precision = 2, scale = 1)
    private BigDecimal notaMedia = BigDecimal.ZERO;

    @Column(name = "total_avaliacoes", nullable = false)
    private int totalAvaliacoes;

    protected Restaurante() {
    }

    public Restaurante(String nome, String cnpj, CategoriaRestaurante categoria, Localizacao localizacao,
                       CondicoesEntrega condicoesEntrega, Horario horario) {
        this.nome = nome;
        this.cnpj = cnpj;
        this.categoria = categoria;
        this.localizacao = localizacao;
        this.condicoesEntrega = condicoesEntrega;
        this.horario = horario;
    }

    public void pausar() {
        this.pausado = true;
    }

    public void retomar() {
        this.pausado = false;
    }

    public void registrarAvaliacao(BigDecimal novaNotaMedia) {
        this.notaMedia = novaNotaMedia;
        this.totalAvaliacoes++;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCnpj() {
        return cnpj;
    }

    public CategoriaRestaurante getCategoria() {
        return categoria;
    }

    public Localizacao getLocalizacao() {
        return localizacao;
    }

    public CondicoesEntrega getCondicoesEntrega() {
        return condicoesEntrega;
    }

    public Horario getHorario() {
        return horario;
    }

    public boolean isPausado() {
        return pausado;
    }

    public BigDecimal getNotaMedia() {
        return notaMedia;
    }

    public int getTotalAvaliacoes() {
        return totalAvaliacoes;
    }
}
