package br.pucminas.volta.antifraude.dominio.regras;

import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.dominio.Historico;

import java.math.BigDecimal;
import java.util.Optional;

/** RN08, rule 3: more than 10 times the average of the previous purchases, when there are at least 3. */
public class CompraMuitoAcimaDaMedia implements RegraFraude {

    public static final String NOME = "COMPRA_10X_ACIMA_DA_MEDIA";
    private static final int MINIMO_DE_ANTERIORES = 3;
    private static final BigDecimal FATOR = BigDecimal.TEN;

    @Override
    public Optional<String> avaliar(CompraEmAvaliacao compra, Historico historico) {
        if (historico.comprasAnteriores() < MINIMO_DE_ANTERIORES) {
            return Optional.empty();
        }
        boolean acima = compra.valor().compareTo(historico.mediaAnteriores().multiply(FATOR)) > 0;
        return acima ? Optional.of(NOME) : Optional.empty();
    }
}
