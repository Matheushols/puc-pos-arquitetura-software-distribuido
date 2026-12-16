package br.pucminas.hospeda.webhooks;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Where a partner wants to be told about its bookings, and which events. */
public record AssinaturaWebhook(UUID id, String parceiroId, String url, Set<String> eventos, Instant criadaEm,
                                int falhasSeguidas, Instant suspensaAte) {
}
