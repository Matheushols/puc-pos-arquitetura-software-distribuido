package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.StatusCobranca;

import java.time.LocalDate;
import java.util.List;

/** A charge as the resident sees it; {@code devidoHoje} includes penalty and interest when it is past due. */
public record LinhaCobrancaDaUnidade(CobrancaId id, Competencia competencia, Dinheiro cota, List<LinhaItem> adicionais,
                                     Dinheiro total, LocalDate vencimento, StatusCobranca status,
                                     Dinheiro devidoHoje, String nossoNumero, String linhaDigitavel,
                                     LocalDate pagoEm, Dinheiro valorPago, Dinheiro multa, Dinheiro juros) {
}
