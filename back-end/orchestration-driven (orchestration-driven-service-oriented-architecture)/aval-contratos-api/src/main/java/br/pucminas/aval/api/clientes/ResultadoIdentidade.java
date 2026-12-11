package br.pucminas.aval.api.clientes;

/** @param motivo why the identity was not confirmed; null when it was */
public record ResultadoIdentidade(boolean aprovada, String motivo) {
}
