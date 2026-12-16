package br.pucminas.bloco.entidades;

import java.util.Objects;

/** An ordinary expense of a month. */
public final class Despesa implements Entidade {

    private final DespesaId id;
    private final CondominioId condominio;
    private final Competencia competencia;
    private final Categoria categoria;
    private final String descricao;
    private final Dinheiro valor;

    public Despesa(DespesaId id, CondominioId condominio, Competencia competencia, Categoria categoria,
                   String descricao, Dinheiro valor) {
        this.id = Objects.requireNonNull(id, "id");
        this.condominio = Objects.requireNonNull(condominio, "condominio");
        this.competencia = Objects.requireNonNull(competencia, "competencia");
        this.categoria = Objects.requireNonNull(categoria, "categoria");
        this.descricao = descricao == null || descricao.isBlank() ? categoria.nome() : descricao.strip();
        this.valor = Objects.requireNonNull(valor, "valor");
        if (!valor.ehPositivo()) throw new IllegalArgumentException("o valor da despesa deve ser positivo");
    }

    public DespesaId id() {
        return id;
    }

    public CondominioId condominio() {
        return condominio;
    }

    public Competencia competencia() {
        return competencia;
    }

    public Categoria categoria() {
        return categoria;
    }

    public String descricao() {
        return descricao;
    }

    public Dinheiro valor() {
        return valor;
    }
}
