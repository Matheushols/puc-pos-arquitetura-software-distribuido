package br.pucminas.despacha.nucleo.dominio;

/** What happened to one plugin in one quote. Only the last three turn into a warning for the client. */
public enum StatusResultado {
    ATENDE,
    NAO_ATENDE,
    FALHOU,
    TEMPO_ESGOTADO,
    SUSPENSO;

    public boolean geraAviso() {
        return this == FALHOU || this == TEMPO_ESGOTADO || this == SUSPENSO;
    }
}
