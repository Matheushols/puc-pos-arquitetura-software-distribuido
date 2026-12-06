package br.pucminas.lastro.pipeline.mensagens;

/**
 * An entry with the category of the first matching rule (RN12, RN13).
 *
 * @param prioridadeRegra    priority of the rule applied; null when no rule matched
 * @param registrarSemTitulo whether that rule allows recording the entry without a bill (RN17)
 */
public record LancamentoCategorizado(LancamentoNormalizado lancamento, String categoria, Integer prioridadeRegra,
                                     boolean registrarSemTitulo) {
}
