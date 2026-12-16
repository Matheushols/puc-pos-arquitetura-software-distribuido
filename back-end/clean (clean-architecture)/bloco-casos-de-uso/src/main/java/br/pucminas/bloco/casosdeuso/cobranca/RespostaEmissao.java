package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;

import java.time.LocalDate;
import java.util.List;

public record RespostaEmissao(String nomeDoCondominio, Competencia competencia, LocalDate vencimento,
                              Dinheiro total, List<LinhaCobranca> cobrancas) {
}
