package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Desviado;
import br.pucminas.lastro.pipeline.nucleo.MetricasFiltro;
import br.pucminas.lastro.pipeline.nucleo.Pipeline;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static br.pucminas.lastro.pipeline.filtros.Lancamentos.normalizado;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GravadoresTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 9);

    @Test
    void soEscreveNaPortaAoConfirmarEContaLidosEDuplicadosPelasMetricas() {
        List<LoteImportacao> gravados = new ArrayList<>();
        Gravador gravador = new Gravador(17, gravados::add);
        GravadorQuarentena quarentena = new GravadorQuarentena();

        List<MetricasFiltro> metricas = Pipeline.<LancamentoNormalizado>comecandoPor(saida -> {
                    saida.emitir(normalizado(1, DIA, "10.00", "PIX"));
                    saida.emitir(normalizado(2, DIA, "0.00", "INFORMATIVO"));
                    saida.emitir(normalizado(3, DIA, "10.00", "PIX"));
                })
                .depois(new Validador(null, null))
                .depois(new Deduplicador(1, Set.of()))
                .depois(new Categorizador(List.of(), "A classificar"))
                .depois(new Conciliador(List.of(), ParametrosConciliacao.PADRAO))
                .desviandoPara(quarentena)
                .terminandoEm(gravador)
                .executar();

        assertThat(gravados).isEmpty();
        gravador.confirmar(quarentena.rejeicoes(), metricas);

        LoteImportacao lote = gravados.getFirst();
        assertThat(lote.importacaoId()).isEqualTo(17);
        assertThat(lote.lancamentos()).extracting(LancamentoConciliado::lancamento)
                .extracting(lancamento -> lancamento.linha()).containsExactly(1, 3);
        assertThat(lote.quarentena()).extracting(Rejeicao::motivo).containsExactly("valor zero");
        assertThat(lote.lidos()).isEqualTo(3);
        assertThat(lote.duplicados()).isZero();
    }

    @Test
    void aQuarentenaSoAceitaRejeicoes() {
        GravadorQuarentena quarentena = new GravadorQuarentena();

        assertThatThrownBy(() -> quarentena.consumir(new Desviado() {
        })).isInstanceOf(IllegalArgumentException.class);
    }
}
