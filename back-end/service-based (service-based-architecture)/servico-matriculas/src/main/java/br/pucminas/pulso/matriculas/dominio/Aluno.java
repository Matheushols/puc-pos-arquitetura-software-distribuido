package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** A student. Lives in the common schema: every service reads it, only Matriculas writes it. */
@Entity
@Table(schema = "comum", name = "aluno")
public class Aluno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, columnDefinition = "bpchar(11)")
    private String cpf;

    @Column(nullable = false)
    private String email;

    private String telefone;

    @Column(nullable = false)
    private LocalDate nascimento;

    @Column(name = "codigo_carteirinha", nullable = false)
    private String codigoCarteirinha;

    protected Aluno() {
    }

    public Aluno(String nome, String cpf, String email, String telefone, LocalDate nascimento, String codigoCarteirinha) {
        this.nome = nome;
        this.cpf = cpf;
        this.email = email;
        this.telefone = telefone;
        this.nascimento = nascimento;
        this.codigoCarteirinha = codigoCarteirinha;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCpf() {
        return cpf;
    }

    public String getEmail() {
        return email;
    }

    public String getTelefone() {
        return telefone;
    }

    public LocalDate getNascimento() {
        return nascimento;
    }

    public String getCodigoCarteirinha() {
        return codigoCarteirinha;
    }
}
