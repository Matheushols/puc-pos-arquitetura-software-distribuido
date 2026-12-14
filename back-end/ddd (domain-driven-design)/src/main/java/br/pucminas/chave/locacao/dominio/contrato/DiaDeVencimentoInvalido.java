package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The due day must exist in every month. */
public class DiaDeVencimentoInvalido extends ExcecaoDeDominio {

    public DiaDeVencimentoInvalido(int dia) {
        super(Natureza.REGRA_VIOLADA, "Dia de vencimento " + dia + " inválido: use de 1 a 28");
    }
}
