package br.pucminas.lastro.dominio;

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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** A customer or supplier, with the names it shows up as in the bank statement (RF02). */
@Entity
@Table(name = "contato")
public class Contato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoContato tipo;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "nome_no_extrato", joinColumns = @JoinColumn(name = "contato_id"))
    @Column(name = "texto_normalizado", nullable = false, length = 120)
    private Set<String> nomesNoExtrato = new LinkedHashSet<>();

    protected Contato() {
    }

    /** Aliases are stored normalized, so they compare with the normalized history (RN07). */
    public Contato(String nome, TipoContato tipo, List<String> nomesNoExtrato) {
        this.nome = nome;
        this.tipo = tipo;
        nomesNoExtrato.stream().map(TextoExtrato::normalizar).filter(texto -> !texto.isEmpty())
                .forEach(this.nomesNoExtrato::add);
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public TipoContato getTipo() {
        return tipo;
    }

    public List<String> getNomesNoExtrato() {
        return List.copyOf(nomesNoExtrato);
    }
}
