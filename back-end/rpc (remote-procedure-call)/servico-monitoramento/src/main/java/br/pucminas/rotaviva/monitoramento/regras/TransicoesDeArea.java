package br.pucminas.rotaviva.monitoramento.regras;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** RN07: which areas the vehicle entered and left between two positions. */
public record TransicoesDeArea(Set<UUID> entradas, Set<UUID> saidas) {

    public static TransicoesDeArea entre(Set<UUID> dentroAntes, Set<UUID> dentroAgora) {
        Set<UUID> entradas = new HashSet<>(dentroAgora);
        entradas.removeAll(dentroAntes);
        Set<UUID> saidas = new HashSet<>(dentroAntes);
        saidas.removeAll(dentroAgora);
        return new TransicoesDeArea(Set.copyOf(entradas), Set.copyOf(saidas));
    }
}
