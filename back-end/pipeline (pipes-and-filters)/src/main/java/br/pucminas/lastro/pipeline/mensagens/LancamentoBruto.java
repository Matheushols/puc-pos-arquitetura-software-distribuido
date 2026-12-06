package br.pucminas.lastro.pipeline.mensagens;

/**
 * An entry exactly as the producer read it: raw text, nothing converted yet.
 *
 * @param linha            position of the entry in the file (the line for CSV, the n-th STMTTRN for OFX)
 * @param fitid            the bank's transaction id; null when the format has none (CSV)
 * @param conteudoOriginal what is shown in the quarantine if the entry is rejected
 */
public record LancamentoBruto(int linha, String data, String valor, String historico, String fitid,
                              String conteudoOriginal) {
}
