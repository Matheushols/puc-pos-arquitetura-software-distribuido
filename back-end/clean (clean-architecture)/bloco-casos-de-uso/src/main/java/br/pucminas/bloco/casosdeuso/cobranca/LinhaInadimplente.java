package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

/** A unit in arrears and what it owes today, with penalty and interest. */
public record LinhaInadimplente(String unidade, int cobrancasVencidas, Competencia maisAntiga,
                                Dinheiro valorOriginal, Dinheiro encargos, Dinheiro totalDevido) {
}
