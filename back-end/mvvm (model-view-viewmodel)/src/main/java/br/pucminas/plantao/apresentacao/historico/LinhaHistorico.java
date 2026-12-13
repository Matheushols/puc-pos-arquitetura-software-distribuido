package br.pucminas.plantao.apresentacao.historico;

/** One moment of a visit, in time order: "20:20 · Reclassificação Verde → Laranja · Enf. Paula · dor no peito". */
public record LinhaHistorico(String quando, String oQue, String quem, String detalhe) {
}
