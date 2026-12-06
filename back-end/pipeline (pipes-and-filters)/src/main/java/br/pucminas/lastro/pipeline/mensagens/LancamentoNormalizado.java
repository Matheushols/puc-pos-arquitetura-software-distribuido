package br.pucminas.lastro.pipeline.mensagens;

import br.pucminas.lastro.dominio.Sentido;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * An entry with typed fields (RN05 to RN07). The date may be null: the validator quarantines it.
 *
 * @param valor positive for credits, negative for debits, always with 2 decimal places
 * @param chave deduplication key, filled in by the deduplicator (RN10)
 */
public record LancamentoNormalizado(int linha, LocalDate data, BigDecimal valor, String historico,
                                    String historicoNormalizado, String fitid, String conteudoOriginal,
                                    String chave) {

    public LancamentoNormalizado comChave(String novaChave) {
        return new LancamentoNormalizado(linha, data, valor, historico, historicoNormalizado, fitid,
                conteudoOriginal, novaChave);
    }

    public Sentido sentido() {
        return Sentido.doValor(valor);
    }
}
