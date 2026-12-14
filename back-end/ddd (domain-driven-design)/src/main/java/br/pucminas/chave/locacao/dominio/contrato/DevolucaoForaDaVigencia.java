package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

import java.time.LocalDate;

/** RN-L12: the move-out date must fall after the notice and within the lease. */
public class DevolucaoForaDaVigencia extends ExcecaoDeDominio {

    public DevolucaoForaDaVigencia(LocalDate devolucao) {
        super(Natureza.REGRA_VIOLADA, "Devolução em " + devolucao + " fora da vigência do contrato");
    }
}
