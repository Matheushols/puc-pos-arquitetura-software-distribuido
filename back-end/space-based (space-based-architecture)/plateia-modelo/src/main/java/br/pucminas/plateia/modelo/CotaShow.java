package br.pucminas.plateia.modelo;

import java.io.Serializable;

/** RN10: half price tickets used so far against the legal quota. */
public record CotaShow(String showId, int meiasUsadas, int cotaMeia) implements Serializable {

    public boolean cabe(int quantidade) {
        return meiasUsadas + quantidade <= cotaMeia;
    }

    public CotaShow somar(int quantidade) {
        return new CotaShow(showId, meiasUsadas + quantidade, cotaMeia);
    }
}
