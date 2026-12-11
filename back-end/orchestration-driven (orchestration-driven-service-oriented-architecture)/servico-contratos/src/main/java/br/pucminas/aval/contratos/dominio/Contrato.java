package br.pucminas.aval.contratos.dominio;

import java.util.UUID;

/** What the operations of this service read; the offer columns are only written. */
public record Contrato(UUID id, UUID pedidoId, StatusContrato status, String envelopeId, boolean envelopeCancelado) {
}
