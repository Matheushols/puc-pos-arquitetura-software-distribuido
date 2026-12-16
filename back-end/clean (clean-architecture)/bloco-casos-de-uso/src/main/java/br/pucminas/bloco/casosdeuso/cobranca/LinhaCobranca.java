package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Dinheiro;

public record LinhaCobranca(String unidade, CobrancaId id, Dinheiro cota, Dinheiro adicionais, Dinheiro total,
                            String nossoNumero, String linhaDigitavel) {
}
