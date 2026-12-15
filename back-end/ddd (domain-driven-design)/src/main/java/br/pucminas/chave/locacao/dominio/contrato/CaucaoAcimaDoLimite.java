package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;
import br.pucminas.chave.comum.Dinheiro;

/** RN-L06: cash deposit of at most 3 rents (art. 38, § 2, Lei 8.245/1991). */
public class CaucaoAcimaDoLimite extends ExcecaoDeDominio {

    public CaucaoAcimaDoLimite(Dinheiro caucao, Dinheiro maximo) {
        super(Natureza.REGRA_VIOLADA,
                "Caução de " + caucao.formatado() + " acima do limite de " + maximo.formatado());
    }
}
