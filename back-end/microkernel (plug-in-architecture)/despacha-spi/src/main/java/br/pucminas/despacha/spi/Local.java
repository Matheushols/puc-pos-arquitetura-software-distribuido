package br.pucminas.despacha.spi;

import java.math.BigDecimal;

/** A ZIP code already resolved by the core (RN04, RN05): plugins never resolve ZIP codes themselves. */
public record Local(String cep, String uf, String cidade, boolean capital, BigDecimal latitude, BigDecimal longitude) {

    public boolean mesmaUf(Local outro) {
        return uf.equals(outro.uf());
    }
}
