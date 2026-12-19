package br.pucminas.garagem.interacoes.dominio;

/** Life cycle of section 17.2. */
public enum StatusProposta {
    ABERTA, CONTRAPROPOSTA, ACEITA, RECUSADA, EXPIRADA, CANCELADA;

    public boolean emNegociacao() {
        return this == ABERTA || this == CONTRAPROPOSTA;
    }
}
