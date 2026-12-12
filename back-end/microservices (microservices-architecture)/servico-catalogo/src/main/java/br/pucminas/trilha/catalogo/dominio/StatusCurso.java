package br.pucminas.trilha.catalogo.dominio;

/** RN02: a course is only published after the administrator approves it. */
public enum StatusCurso {
    RASCUNHO("em rascunho"),
    EM_APROVACAO("em aprovação"),
    PUBLICADO("publicado"),
    DESPUBLICADO("retirado do catálogo");

    private final String descricao;

    StatusCurso(String descricao) {
        this.descricao = descricao;
    }

    public String descricao() {
        return descricao;
    }
}
