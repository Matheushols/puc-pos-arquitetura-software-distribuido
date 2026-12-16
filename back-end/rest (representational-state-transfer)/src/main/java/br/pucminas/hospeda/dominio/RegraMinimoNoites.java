package br.pucminas.hospeda.dominio;

import java.time.LocalDate;

/** RN04: a stay that includes any night between {@code inicio} and {@code fim} needs at least {@code minimo}. */
public record RegraMinimoNoites(Long id, LocalDate inicio, LocalDate fim, int minimo) {

    public boolean aplicaA(Estadia estadia) {
        return estadia.incluiAlgumaNoiteEntre(inicio, fim);
    }

    public boolean violadaPor(Estadia estadia) {
        return aplicaA(estadia) && estadia.noites() < minimo;
    }
}
