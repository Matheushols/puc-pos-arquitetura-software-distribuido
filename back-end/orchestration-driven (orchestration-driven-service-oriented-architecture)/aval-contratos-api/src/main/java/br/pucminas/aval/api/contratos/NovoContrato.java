package br.pucminas.aval.api.contratos;

import br.pucminas.aval.api.simulador.Oferta;

import java.util.UUID;

public record NovoContrato(UUID pedidoId, UUID clienteId, Oferta oferta) {
}
