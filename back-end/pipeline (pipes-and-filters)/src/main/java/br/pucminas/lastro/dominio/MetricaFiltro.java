package br.pucminas.lastro.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** What one filter did in one import (observability, section 6.2). */
@Entity
@Table(name = "metrica_filtro")
public class MetricaFiltro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "importacao_id")
    private Importacao importacao;

    @Column(nullable = false)
    private int ordem;

    @Column(nullable = false, length = 60)
    private String filtro;

    @Column(nullable = false)
    private int entradas;

    @Column(nullable = false)
    private int saidas;

    @Column(nullable = false)
    private int descartes;

    @Column(name = "duracao_ms", nullable = false)
    private long duracaoMs;

    protected MetricaFiltro() {
    }

    public MetricaFiltro(Importacao importacao, int ordem, String filtro, int entradas, int saidas, int descartes,
                         long duracaoMs) {
        this.importacao = importacao;
        this.ordem = ordem;
        this.filtro = filtro;
        this.entradas = entradas;
        this.saidas = saidas;
        this.descartes = descartes;
        this.duracaoMs = duracaoMs;
    }

    public int getOrdem() {
        return ordem;
    }

    public String getFiltro() {
        return filtro;
    }

    public int getEntradas() {
        return entradas;
    }

    public int getSaidas() {
        return saidas;
    }

    public int getDescartes() {
        return descartes;
    }

    public long getDuracaoMs() {
        return duracaoMs;
    }
}
