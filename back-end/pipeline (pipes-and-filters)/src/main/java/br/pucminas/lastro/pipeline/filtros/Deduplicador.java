package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.Hash;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Tester (RN10, RN11): computes the key of each entry and drops the ones already recorded or
 * already seen in this file. Its state lives only for one import.
 */
public final class Deduplicador implements Filtro<LancamentoNormalizado, LancamentoNormalizado> {

    static final String PREFIXO_FITID = "FITID:";

    private final long contaId;
    private final Set<String> chavesVistas;
    private final Map<String, Integer> ocorrencias = new HashMap<>();

    /** @param chavesGravadas keys already recorded for the account around the statement's period */
    public Deduplicador(long contaId, Set<String> chavesGravadas) {
        this.contaId = contaId;
        this.chavesVistas = new HashSet<>(chavesGravadas);
    }

    @Override
    public void processar(LancamentoNormalizado lancamento, Saida<LancamentoNormalizado> saida) {
        String chave = chave(lancamento);
        if (chavesVistas.add(chave)) {
            saida.emitir(lancamento.comChave(chave));
        } else {
            saida.descartar();
        }
    }

    /**
     * With a FITID the key is the FITID (the account is part of the unique constraint). Without one,
     * it is a hash of the entry plus its ordinal among identical entries of the same file, so two
     * equal fees on the same day stay two entries.
     */
    private String chave(LancamentoNormalizado lancamento) {
        if (lancamento.fitid() != null && !lancamento.fitid().isBlank()) {
            return PREFIXO_FITID + lancamento.fitid().strip();
        }
        String conteudo = String.join("|", String.valueOf(contaId), lancamento.data().toString(),
                lancamento.valor().toPlainString(), lancamento.historicoNormalizado());
        int ordinal = ocorrencias.merge(conteudo, 1, Integer::sum);
        return Hash.sha256(conteudo + "|" + ordinal);
    }
}
