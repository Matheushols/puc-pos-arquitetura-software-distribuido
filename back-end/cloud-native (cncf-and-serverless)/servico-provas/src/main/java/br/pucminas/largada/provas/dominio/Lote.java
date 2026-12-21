package br.pucminas.largada.provas.dominio;

import java.math.BigDecimal;
import java.time.Instant;

/** RN03: a price that holds until a date, a number of entries sold, or both. The last lot has no end. */
public record Lote(String nome, BigDecimal preco, Instant ate, Integer ateQuantidade) {

    boolean temFim() {
        return ate != null || ateQuantidade != null;
    }
}
