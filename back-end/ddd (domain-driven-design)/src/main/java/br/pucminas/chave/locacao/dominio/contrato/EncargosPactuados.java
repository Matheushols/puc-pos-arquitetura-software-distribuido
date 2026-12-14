package br.pucminas.chave.locacao.dominio.contrato;

import org.jmolecules.ddd.annotation.ValueObject;

import java.math.BigDecimal;
import java.util.Objects;

/** RN-F03: late payment penalty and monthly interest, in percent. Contractual, copied to Financeiro. */
@ValueObject
public record EncargosPactuados(BigDecimal multaPct, BigDecimal jurosMesPct) {

    public EncargosPactuados {
        Objects.requireNonNull(multaPct, "multaPct");
        Objects.requireNonNull(jurosMesPct, "jurosMesPct");
    }
}
