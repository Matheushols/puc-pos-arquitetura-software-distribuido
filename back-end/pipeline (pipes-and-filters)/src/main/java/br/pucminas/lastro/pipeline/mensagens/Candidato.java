package br.pucminas.lastro.pipeline.mensagens;

/**
 * A bill that may settle an entry, with its score (RN16).
 *
 * @param versao version of the bill when the import started, checked again when writing (RN20)
 */
public record Candidato(long tituloId, long versao, int pontuacao) {
}
