package br.coop.sol.rateio;

import br.coop.sol.plataforma.erros.RegraViolada;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * RN03: the quota covers up to 80% of the average consumption. It is rounded down to the two decimal places of the
 * distributor's list, because rounding up would pass the limit.
 */
final class DimensionamentoDeCota {

    private static final BigDecimal PARTE_DO_CONSUMO_PCT = BigDecimal.valueOf(80);
    private static final int CASAS_DO_PERCENTUAL = 2;

    private DimensionamentoDeCota() {
    }

    static BigDecimal percentual(PedidoDeCota pedido, BigDecimal geracaoMensalEsperadaKwh) {
        BigDecimal percentual = pedido.consumoMedioKwh().multiply(PARTE_DO_CONSUMO_PCT)
                .divide(geracaoMensalEsperadaKwh, CASAS_DO_PERCENTUAL, RoundingMode.DOWN);
        if (percentual.signum() == 0) {
            throw RegraViolada.invalida("consumo-insuficiente",
                    "O consumo da unidade " + pedido.numeroUc() + " não chega à menor cota da usina (0,01%).");
        }
        return percentual;
    }
}
