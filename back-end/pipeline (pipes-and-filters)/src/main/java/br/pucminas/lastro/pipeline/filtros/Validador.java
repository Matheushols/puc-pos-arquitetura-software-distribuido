package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Tester (RN08, RN09): a bad entry goes to the quarantine with the reason and the rest of the
 * statement goes on.
 */
public final class Validador implements Filtro<LancamentoNormalizado, LancamentoNormalizado> {

    static final String SEM_DATA = "sem data";
    static final String LINHA_DE_SALDO = "linha de saldo";
    static final String VALOR_ZERO = "valor zero";
    static final String FORA_DO_PERIODO = "data fora do período do extrato";

    private final LocalDate inicio;
    private final LocalDate fim;

    /** The period is the statement's DTSTART and DTEND; either may be null when not declared. */
    public Validador(LocalDate inicio, LocalDate fim) {
        this.inicio = inicio;
        this.fim = fim;
    }

    @Override
    public void processar(LancamentoNormalizado lancamento, Saida<LancamentoNormalizado> saida) {
        motivoDaRejeicao(lancamento).ifPresentOrElse(
                motivo -> saida.desviar(new Rejeicao(lancamento.linha(), lancamento.conteudoOriginal(), motivo)),
                () -> saida.emitir(lancamento));
    }

    private Optional<String> motivoDaRejeicao(LancamentoNormalizado lancamento) {
        if (lancamento.data() == null) {
            return Optional.of(SEM_DATA);
        }
        if (lancamento.historicoNormalizado().startsWith("SALDO")) {
            return Optional.of(LINHA_DE_SALDO);
        }
        if (lancamento.valor().signum() == 0) {
            return Optional.of(VALOR_ZERO);
        }
        if (foraDoPeriodo(lancamento.data())) {
            return Optional.of(FORA_DO_PERIODO);
        }
        return Optional.empty();
    }

    private boolean foraDoPeriodo(LocalDate data) {
        return (inicio != null && data.isBefore(inicio)) || (fim != null && data.isAfter(fim));
    }
}
