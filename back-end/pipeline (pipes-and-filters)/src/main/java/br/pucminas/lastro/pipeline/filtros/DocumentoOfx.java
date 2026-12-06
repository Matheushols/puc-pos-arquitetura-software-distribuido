package br.pucminas.lastro.pipeline.filtros;

import java.util.List;
import java.util.Map;

/**
 * OFX reduced to what the reader needs, whatever the version.
 *
 * @param conta       leaf tags of the statement before the transactions (BANKID, ACCTID, DTSTART...)
 * @param transacoes  leaf tags of each STMTTRN, in file order
 */
record DocumentoOfx(Map<String, String> conta, List<Map<String, String>> transacoes) {
}
