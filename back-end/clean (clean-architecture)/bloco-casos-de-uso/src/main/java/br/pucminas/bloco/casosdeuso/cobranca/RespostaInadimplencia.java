package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.Dinheiro;

import java.time.LocalDate;
import java.util.List;

public record RespostaInadimplencia(String nomeDoCondominio, LocalDate data, List<LinhaInadimplente> unidades,
                                    Dinheiro totalDevido) {
}
