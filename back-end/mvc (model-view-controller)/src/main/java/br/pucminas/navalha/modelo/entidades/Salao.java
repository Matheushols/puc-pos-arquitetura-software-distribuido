package br.pucminas.navalha.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Duration;
import java.time.ZoneId;

@Entity
public class Salao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String slug;
    private String nome;
    private String fuso;
    private int antecedenciaMinimaMin;
    private int janelaDias;

    protected Salao() {
    }

    public Salao(String slug, String nome, ZoneId fuso, int antecedenciaMinimaMin, int janelaDias) {
        atualizar(slug, nome, fuso, antecedenciaMinimaMin, janelaDias);
    }

    public void atualizar(String slug, String nome, ZoneId fuso, int antecedenciaMinimaMin, int janelaDias) {
        this.slug = slug;
        this.nome = nome;
        this.fuso = fuso.getId();
        this.antecedenciaMinimaMin = antecedenciaMinimaMin;
        this.janelaDias = janelaDias;
    }

    public ZoneId zona() {
        return ZoneId.of(fuso);
    }

    public Duration antecedenciaMinima() {
        return Duration.ofMinutes(antecedenciaMinimaMin);
    }

    public Long getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getNome() {
        return nome;
    }

    public int getAntecedenciaMinimaMin() {
        return antecedenciaMinimaMin;
    }

    public int getJanelaDias() {
        return janelaDias;
    }
}
