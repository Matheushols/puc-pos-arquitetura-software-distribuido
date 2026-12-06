package br.pucminas.despacha.nucleo.dominio;

import br.pucminas.despacha.spi.Modalidade;

/** Which options the free-shipping rule may make free (RN13). */
public enum ModalidadeGratis {
    QUALQUER,
    DOMICILIO;

    public boolean permite(Modalidade modalidade) {
        return this == QUALQUER || modalidade == Modalidade.DOMICILIO;
    }
}
