package br.coop.sol.compensacao;

import java.math.BigDecimal;
import java.time.YearMonth;

/** What the operator checks before approving the charges. The pending ones are counted in the statements. */
public record ResumoDoFechamento(String distribuidora, YearMonth mes, Situacao situacao, int demonstrativos,
                                 int pendentes, BigDecimal economiaTotal, BigDecimal assinaturaTotal) {

    public enum Situacao { IMPORTADO, APROVADO }
}
