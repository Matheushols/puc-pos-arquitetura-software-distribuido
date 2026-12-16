package br.pucminas.bloco.entidades;

import java.util.Objects;

/** An apartment or penthouse, with its ideal fraction (RN01). */
public final class Unidade implements Entidade {

    private final UnidadeId id;
    private final CondominioId condominio;
    private final String identificacao;
    private final FracaoIdeal fracao;

    public Unidade(UnidadeId id, CondominioId condominio, String identificacao, FracaoIdeal fracao) {
        this.id = Objects.requireNonNull(id, "id");
        this.condominio = Objects.requireNonNull(condominio, "condominio");
        if (identificacao == null || identificacao.isBlank()) {
            throw new IllegalArgumentException("identificação da unidade obrigatória");
        }
        this.identificacao = identificacao.strip();
        this.fracao = Objects.requireNonNull(fracao, "fracao");
    }

    public UnidadeId id() {
        return id;
    }

    public CondominioId condominio() {
        return condominio;
    }

    public String identificacao() {
        return identificacao;
    }

    public FracaoIdeal fracao() {
        return fracao;
    }
}
