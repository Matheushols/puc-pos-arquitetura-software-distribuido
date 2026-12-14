package br.pucminas.chave.anuncios.dominio;

import org.jmolecules.ddd.annotation.ValueObject;

import java.math.BigDecimal;

/** What the home is like. Only Anúncios cares about this: for Locação a home is just an ad id and an owner. */
@ValueObject
public record Caracteristicas(int quartos, BigDecimal areaM2) {

    public Caracteristicas {
        if (quartos < 0) throw new IllegalArgumentException("Quantidade de quartos negativa");
        if (areaM2 == null || areaM2.signum() <= 0) throw new IllegalArgumentException("Área precisa ser positiva");
    }
}
