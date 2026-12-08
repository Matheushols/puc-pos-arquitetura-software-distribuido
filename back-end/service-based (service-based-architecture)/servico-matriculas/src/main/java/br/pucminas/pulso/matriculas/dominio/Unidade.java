package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A gym of the chain. Lives in the common schema, which Matriculas owns. */
@Entity
@Table(schema = "comum", name = "unidade")
public class Unidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String cidade;

    @Column(name = "fuso_horario", nullable = false)
    private String fusoHorario;

    protected Unidade() {
    }

    public Unidade(String nome, String cidade, String fusoHorario) {
        this.nome = nome;
        this.cidade = cidade;
        this.fusoHorario = fusoHorario;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCidade() {
        return cidade;
    }

    public String getFusoHorario() {
        return fusoHorario;
    }
}
