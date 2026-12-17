package br.pucminas.rotaviva.ingestao.regras;

/** A field of the message that breaks a rule, as reported in BadRequest.FieldViolation. */
public record Violacao(String campo, String motivo) {
}
