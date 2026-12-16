package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.StatusCobranca;

import java.time.LocalDate;

public record RespostaPagamento(CobrancaId cobranca, String unidade, Competencia competencia, Dinheiro total,
                                LocalDate pagoEm, long diasDeAtraso, Dinheiro multa, Dinheiro juros,
                                Dinheiro valorPago, StatusCobranca status) {
}
