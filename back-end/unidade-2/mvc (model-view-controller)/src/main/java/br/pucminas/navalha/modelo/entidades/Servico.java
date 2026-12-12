package br.pucminas.navalha.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;
import java.time.Duration;

@Entity
public class Servico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Salao salao;

    private String nome;
    private int duracaoMin;
    private BigDecimal preco;
    private boolean ativo;

    protected Servico() {
    }

    public Servico(Salao salao, String nome, int duracaoMin, BigDecimal preco, boolean ativo) {
        this.salao = salao;
        atualizar(nome, duracaoMin, preco, ativo);
    }

    /** RN13: changing the price list does not touch bookings already made, which keep their own copy. */
    public void atualizar(String nome, int duracaoMin, BigDecimal preco, boolean ativo) {
        this.nome = nome;
        this.duracaoMin = duracaoMin;
        this.preco = preco;
        this.ativo = ativo;
    }

    public Duration duracao() {
        return Duration.ofMinutes(duracaoMin);
    }

    public Long getId() {
        return id;
    }

    public Salao getSalao() {
        return salao;
    }

    public String getNome() {
        return nome;
    }

    public int getDuracaoMin() {
        return duracaoMin;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
