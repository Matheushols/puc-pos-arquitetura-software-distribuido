package br.pucminas.aval.fluxo;

import java.time.Instant;

/** One step of the request, for "step by step" tracking (RF03). */
public record Etapa(Situacao situacao, String descricao, Instant em) {
}
