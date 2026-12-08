package br.pucminas.pulso.aulas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A kind of group class, with its length. */
@Entity
@Table(schema = "aulas", name = "modalidade")
public class Modalidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(name = "duracao_min", nullable = false)
    private int duracaoMin;

    protected Modalidade() {
    }

    public Modalidade(String nome, int duracaoMin) {
        this.nome = nome;
        this.duracaoMin = duracaoMin;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public int getDuracaoMin() {
        return duracaoMin;
    }
}
