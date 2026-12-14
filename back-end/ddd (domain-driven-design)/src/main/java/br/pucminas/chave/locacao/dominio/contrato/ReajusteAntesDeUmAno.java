package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

import java.time.LocalDate;

/** RN-L08: the rent is reviewed at most once every 12 months. */
public class ReajusteAntesDeUmAno extends ExcecaoDeDominio {

    public ReajusteAntesDeUmAno(LocalDate ultimo, LocalDate data) {
        super(Natureza.CONFLITO, "Reajuste em " + data + " antes de completar 12 meses de " + ultimo);
    }
}
