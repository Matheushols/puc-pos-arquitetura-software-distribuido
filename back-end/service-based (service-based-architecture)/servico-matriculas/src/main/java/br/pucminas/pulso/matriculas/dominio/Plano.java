package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** A plan (RN01), offered in the units listed in plano_unidade. */
@Entity
@Table(schema = "matriculas", name = "plano")
public class Plano {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(name = "valor_mensal", nullable = false)
    private BigDecimal valorMensal;

    @Column(name = "meses_fidelidade", nullable = false)
    private int mesesFidelidade;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Abrangencia abrangencia;

    @Enumerated(EnumType.STRING)
    @Column(name = "faixa_horario", nullable = false)
    private FaixaHorario faixaHorario;

    @Column(nullable = false)
    private boolean ativo;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(schema = "matriculas", name = "plano_unidade", joinColumns = @JoinColumn(name = "plano_id"))
    @Column(name = "unidade_id")
    private Set<Long> unidades = new HashSet<>();

    protected Plano() {
    }

    public Plano(String nome, BigDecimal valorMensal, int mesesFidelidade, Abrangencia abrangencia,
                 FaixaHorario faixaHorario, Set<Long> unidades) {
        this.nome = nome;
        this.valorMensal = valorMensal;
        this.mesesFidelidade = mesesFidelidade;
        this.abrangencia = abrangencia;
        this.faixaHorario = faixaHorario;
        this.ativo = true;
        this.unidades = new HashSet<>(unidades);
    }

    public boolean ofereceNaUnidade(Long unidadeId) {
        return unidades.contains(unidadeId);
    }

    public boolean temFidelidade() {
        return mesesFidelidade > 0;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public BigDecimal getValorMensal() {
        return valorMensal;
    }

    public int getMesesFidelidade() {
        return mesesFidelidade;
    }

    public Abrangencia getAbrangencia() {
        return abrangencia;
    }

    public FaixaHorario getFaixaHorario() {
        return faixaHorario;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Set<Long> getUnidades() {
        return Set.copyOf(unidades);
    }
}
