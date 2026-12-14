package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L11: the employer transfer waiver needs at least 30 days of notice. */
public class AvisoInsuficienteParaDispensa extends ExcecaoDeDominio {

    public AvisoInsuficienteParaDispensa(long dias) {
        super(Natureza.REGRA_VIOLADA, "A dispensa da multa exige aviso de 30 dias; foram " + dias);
    }
}
