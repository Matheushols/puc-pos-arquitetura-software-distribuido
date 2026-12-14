package br.pucminas.chave.comum;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PeriodoTest {

    private final Periodo vigencia = Periodo.deMeses(LocalDate.of(2027, 1, 15), 30);

    @Test
    void trintaMesesDoExemplo() {
        assertThat(vigencia.fim()).isEqualTo(LocalDate.of(2029, 7, 14));
        assertThat(vigencia.meses()).isEqualTo(30);
    }

    @Test
    void mesesRestantesDepoisDaDevolucao() {
        assertThat(vigencia.mesesRestantesApos(LocalDate.of(2028, 7, 15))).isEqualTo(12);
    }

    @Test
    void mesIncompletoNaoContaComoRestante() {
        assertThat(vigencia.mesesRestantesApos(LocalDate.of(2028, 7, 20))).isEqualTo(11);
    }
}
