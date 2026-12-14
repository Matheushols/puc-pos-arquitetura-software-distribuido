package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** Only the parties of the lease (and the guarantor, with a guarantee by surety) sign it. */
public class SignatarioDesconhecido extends ExcecaoDeDominio {

    public SignatarioDesconhecido(Signatario signatario) {
        super(Natureza.REGRA_VIOLADA, "O contrato não tem assinatura de " + signatario);
    }
}
