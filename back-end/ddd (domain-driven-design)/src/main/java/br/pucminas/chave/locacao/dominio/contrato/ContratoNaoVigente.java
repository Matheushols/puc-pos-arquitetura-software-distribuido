package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The lease is not in force, so the operation is not possible. */
public class ContratoNaoVigente extends ExcecaoDeDominio {

    public ContratoNaoVigente(StatusContrato status) {
        super(Natureza.CONFLITO, "O contrato está " + status);
    }
}
