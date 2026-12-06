package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.TextoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoCategorizado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Builders for the messages used by the filter tests. */
final class Lancamentos {

    private Lancamentos() {
    }

    static LancamentoNormalizado normalizado(int linha, LocalDate data, String valor, String historico) {
        return new LancamentoNormalizado(linha, data, new BigDecimal(valor), historico,
                TextoExtrato.normalizar(historico), null, "linha " + linha, null);
    }

    static LancamentoNormalizado comFitid(LancamentoNormalizado lancamento, String fitid) {
        return new LancamentoNormalizado(lancamento.linha(), lancamento.data(), lancamento.valor(),
                lancamento.historico(), lancamento.historicoNormalizado(), fitid, lancamento.conteudoOriginal(), null);
    }

    static LancamentoCategorizado categorizado(LancamentoNormalizado lancamento, String categoria,
                                               boolean registrarSemTitulo) {
        return new LancamentoCategorizado(lancamento, categoria, 1, registrarSemTitulo);
    }
}
