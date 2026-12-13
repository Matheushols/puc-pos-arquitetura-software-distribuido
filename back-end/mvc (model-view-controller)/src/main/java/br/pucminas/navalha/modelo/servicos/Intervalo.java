package br.pucminas.navalha.modelo.servicos;

import java.time.Instant;

/** A half-open interval [inicio, fim): one that ends at 10:30 does not cross one that starts at 10:30 (RN02). */
public record Intervalo(Instant inicio, Instant fim) {

    public boolean cruza(Intervalo outro) {
        return inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim);
    }
}
