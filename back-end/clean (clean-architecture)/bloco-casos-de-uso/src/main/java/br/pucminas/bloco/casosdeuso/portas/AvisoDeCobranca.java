package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

import java.time.LocalDate;

/** The content of the notice of a new charge. Who receives it is up to the adapter. */
public record AvisoDeCobranca(String condominio, String unidade, Competencia competencia, Dinheiro valor,
                              LocalDate vencimento, String linhaDigitavel) {
}
