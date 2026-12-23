package br.coop.sol.geracao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

public record Usina(UUID id, String nome, BigDecimal potenciaKwp, String distribuidora, LocalDate conexao,
                    BigDecimal fatorCapacidade) {

    private static final BigDecimal HORAS_NO_MES = BigDecimal.valueOf(730);
    private static final BigDecimal HORAS_NO_DIA = BigDecimal.valueOf(24);

    /** Section 19.3: power x 730 h x capacity factor. The base of the quotas, before any month is measured. */
    public BigDecimal geracaoMensalEsperadaKwh() {
        return potenciaKwp.multiply(HORAS_NO_MES).multiply(fatorCapacidade).setScale(2, RoundingMode.HALF_UP);
    }

    /** No plant injects more than its nominal power for 24 hours. */
    public BigDecimal limiteDiarioKwh() {
        return potenciaKwp.multiply(HORAS_NO_DIA);
    }
}
