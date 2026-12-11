package br.pucminas.aval.fluxo;

import java.util.UUID;

/** @param contratoId only when it ends {@link Situacao#CONCLUIDO} */
public record ResultadoConcessao(Situacao situacao, String motivo, UUID contratoId) {
}
