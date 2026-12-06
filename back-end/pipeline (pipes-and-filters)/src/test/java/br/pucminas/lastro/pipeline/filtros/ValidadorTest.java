package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static br.pucminas.lastro.pipeline.filtros.Lancamentos.normalizado;
import static org.assertj.core.api.Assertions.assertThat;

class ValidadorTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 9);
    private static final LocalDate FIM = LocalDate.of(2026, 11, 13);

    private final Validador validador = new Validador(INICIO, FIM);

    @Test
    void desviaValorZero() { // T06
        assertThat(motivo(normalizado(1, INICIO, "0.00", "LANCAMENTO INFORMATIVO"))).isEqualTo("valor zero");
    }

    @Test
    void desviaLinhaDeSaldo() { // T07
        assertThat(motivo(normalizado(1, INICIO, "18342.10", "Saldo do dia"))).isEqualTo("linha de saldo");
    }

    @Test
    void desviaDataForaDoPeriodoDeclarado() { // T08
        assertThat(motivo(normalizado(1, INICIO.minusDays(1), "1.00", "PIX"))).isEqualTo("data fora do período do extrato");
        assertThat(motivo(normalizado(1, FIM.plusDays(1), "1.00", "PIX"))).isEqualTo("data fora do período do extrato");
    }

    @Test
    void desviaLancamentoSemData() {
        assertThat(motivo(normalizado(1, null, "1.00", "PIX"))).isEqualTo("sem data");
    }

    @Test
    void semPeriodoDeclaradoQualquerDataValeEOsLimitesSaoInclusivos() {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        new Validador(null, null).processar(normalizado(1, LocalDate.of(2020, 1, 1), "1.00", "PIX"), saida);
        validador.processar(normalizado(2, INICIO, "1.00", "PIX"), saida);
        validador.processar(normalizado(3, FIM, "1.00", "PIX"), saida);

        assertThat(saida.emitidos).extracting(LancamentoNormalizado::linha).containsExactly(1, 2, 3);
    }

    @Test
    void umaLinhaRuimNaoDerrubaAsOutras() { // RN09, quality scenario of section 6.1
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();
        List<LancamentoNormalizado> entrada = IntStream.rangeClosed(1, 503)
                .mapToObj(linha -> normalizado(linha, INICIO, linha % 100 == 0 ? "0.00" : "10.00", "PIX"))
                .toList();

        entrada.forEach(lancamento -> validador.processar(lancamento, saida));

        assertThat(saida.emitidos).hasSize(498);
        assertThat(saida.desviados).hasSize(5);
    }

    private String motivo(LancamentoNormalizado lancamento) {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();
        validador.processar(lancamento, saida);
        assertThat(saida.emitidos).isEmpty();
        return ((Rejeicao) saida.desviados.getFirst()).motivo();
    }
}
