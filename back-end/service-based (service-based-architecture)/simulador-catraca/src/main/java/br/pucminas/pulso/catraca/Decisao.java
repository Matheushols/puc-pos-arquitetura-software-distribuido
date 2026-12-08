package br.pucminas.pulso.catraca;

/** What the turnstile does and shows on its display. motivo is null when the entry is allowed. */
public record Decisao(boolean liberar, String motivo, String mensagemVisor, Modo modo) {
}
