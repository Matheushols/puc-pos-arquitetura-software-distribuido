package br.pucminas.volta.antifraude.dominio.regras;

import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.dominio.Historico;

import java.math.BigDecimal;
import java.util.Optional;

/** RN08, rule 2: the first purchase of the user is above R$ 3,000.00. */
public class PrimeiraCompraAlta implements RegraFraude {

    public static final String NOME = "PRIMEIRA_COMPRA_ACIMA_DE_3000";
    private static final BigDecimal LIMITE = new BigDecimal("3000.00");

    @Override
    public Optional<String> avaliar(CompraEmAvaliacao compra, Historico historico) {
        boolean primeira = historico.comprasAnteriores() == 0;
        return primeira && compra.valor().compareTo(LIMITE) > 0 ? Optional.of(NOME) : Optional.empty();
    }
}
