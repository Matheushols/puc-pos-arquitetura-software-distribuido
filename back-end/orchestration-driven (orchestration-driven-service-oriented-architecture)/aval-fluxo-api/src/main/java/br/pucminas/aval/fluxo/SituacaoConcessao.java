package br.pucminas.aval.fluxo;

import br.pucminas.aval.api.simulador.Oferta;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Answer of the query.
 *
 * @param motivo   why it was refused, closed or cancelled; or what the current wait is about
 * @param prazo    until when the current wait lasts (analyst, acceptance, signature, new PIX key); null otherwise
 * @param oferta   once calculated
 */
public record SituacaoConcessao(Situacao situacao, String motivo, UUID clienteId, Oferta oferta, Instant prazo,
                                List<Etapa> etapas) {
}
