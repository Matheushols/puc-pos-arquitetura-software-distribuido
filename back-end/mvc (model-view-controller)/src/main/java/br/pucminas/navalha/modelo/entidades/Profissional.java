package br.pucminas.navalha.modelo.entidades;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Entity
public class Profissional {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Salao salao;

    private String nome;
    private BigDecimal percentualComissao;
    private boolean ativo;

    @ManyToMany
    @JoinTable(name = "profissional_servico",
            joinColumns = @JoinColumn(name = "profissional_id"),
            inverseJoinColumns = @JoinColumn(name = "servico_id"))
    private Set<Servico> servicos = new HashSet<>();

    @OneToMany(mappedBy = "profissional", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Jornada> jornadas = new HashSet<>();

    protected Profissional() {
    }

    public Profissional(Salao salao, String nome, BigDecimal percentualComissao, boolean ativo, Set<Servico> servicos) {
        this.salao = salao;
        atualizar(nome, percentualComissao, ativo, servicos);
    }

    public void atualizar(String nome, BigDecimal percentualComissao, boolean ativo, Set<Servico> servicos) {
        this.nome = nome;
        this.percentualComissao = percentualComissao;
        this.ativo = ativo;
        this.servicos.clear();
        this.servicos.addAll(servicos);
    }

    public boolean faz(Servico servico) {
        return servicos.stream().anyMatch(s -> s.getId().equals(servico.getId()));
    }

    public Optional<Jornada> jornadaDe(DayOfWeek dia) {
        return jornadas.stream().filter(j -> j.getDia() == dia).findFirst();
    }

    /** Replaces the journey of one day; {@code inicio == null} makes it a day off. */
    public void definirJornada(DayOfWeek dia, LocalTime inicio, LocalTime fim, LocalTime pausaInicio, LocalTime pausaFim) {
        jornadas.removeIf(j -> j.getDia() == dia);
        if (inicio != null) {
            jornadas.add(new Jornada(this, dia, inicio, fim, pausaInicio, pausaFim));
        }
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

    public BigDecimal getPercentualComissao() {
        return percentualComissao;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Set<Servico> getServicos() {
        return Set.copyOf(servicos);
    }
}
