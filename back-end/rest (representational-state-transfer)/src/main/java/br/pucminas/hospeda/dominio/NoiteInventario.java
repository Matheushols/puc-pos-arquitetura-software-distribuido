package br.pucminas.hospeda.dominio;

import java.time.LocalDate;

/** RN01: for each room type and night, how many units exist and how many were sold. */
public record NoiteInventario(LocalDate noite, int total, int vendidos, boolean vendasFechadas) {

    public int livres() {
        return vendasFechadas ? 0 : Math.max(0, total - vendidos);
    }
}
