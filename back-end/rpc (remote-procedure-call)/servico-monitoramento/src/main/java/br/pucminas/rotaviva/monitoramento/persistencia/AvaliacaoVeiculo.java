package br.pucminas.rotaviva.monitoramento.persistencia;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import br.pucminas.rotaviva.monitoramento.regras.EstadoDesvio;

/** What the fence rules remember about a vehicle between two positions. */
public record AvaliacaoVeiculo(Instant ultimoInstante, boolean ultimaIgnicao, EstadoDesvio desvio,
        Set<UUID> areasDentro) {

    public static AvaliacaoVeiculo inicial() {
        return new AvaliacaoVeiculo(Instant.EPOCH, false, EstadoDesvio.DENTRO, Set.of());
    }
}
