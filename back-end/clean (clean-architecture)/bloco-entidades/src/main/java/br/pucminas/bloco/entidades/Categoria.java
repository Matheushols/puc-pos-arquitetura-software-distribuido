package br.pucminas.bloco.entidades;

/** Ordinary expense categories. */
public enum Categoria {
    AGUA_ESGOTO("Água e esgoto"),
    ENERGIA("Energia das áreas comuns"),
    PORTARIA("Portaria"),
    LIMPEZA("Limpeza"),
    MANUTENCAO("Manutenção"),
    SEGURO("Seguro predial"),
    ADMINISTRACAO("Administração"),
    OUTRAS("Outras despesas");

    private final String nome;

    Categoria(String nome) {
        this.nome = nome;
    }

    public String nome() {
        return nome;
    }
}
