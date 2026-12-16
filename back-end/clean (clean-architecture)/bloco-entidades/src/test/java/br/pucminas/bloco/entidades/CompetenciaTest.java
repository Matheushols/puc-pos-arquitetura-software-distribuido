package br.pucminas.bloco.entidades;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CompetenciaTest {

    private final CalendarioBancario calendario = CalendarioBancario.nacional();

    @Test
    void dezembroVenceNaTercaFeira5DeJaneiro() {
        assertThat(Competencia.de("2026-12").vencimento(5, calendario)).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    void t07VencimentoNoDomingoPassaParaODiaUtilSeguinte() {
        // 05/09/2027 is a Sunday.
        assertThat(Competencia.de("2027-08").vencimento(5, calendario)).isEqualTo(LocalDate.of(2027, 9, 6));
    }

    @Test
    void vencimentoNoFeriadoPassaParaODiaUtilSeguinte() {
        // 07/09/2026 (Independence Day) is a Monday.
        assertThat(Competencia.de("2026-08").vencimento(7, calendario)).isEqualTo(LocalDate.of(2026, 9, 8));
    }

    @Test
    void carnavalNaoTemExpedienteBancario() {
        // Easter 2027 is on 28/03, so Carnival is on 08/02 and 09/02.
        assertThat(CalendarioBancario.pascoa(2027)).isEqualTo(LocalDate.of(2027, 3, 28));
        assertThat(calendario.ehDiaUtil(LocalDate.of(2027, 2, 8))).isFalse();
        assertThat(calendario.ehDiaUtil(LocalDate.of(2027, 2, 9))).isFalse();
        assertThat(calendario.ehDiaUtil(LocalDate.of(2027, 2, 10))).isTrue();
    }

    @Test
    void rotuloDaCompetencia() {
        assertThat(Competencia.de("2026-12").rotulo()).isEqualTo("12/2026");
        assertThat(Competencia.de("2026-12")).hasToString("2026-12");
    }
}
