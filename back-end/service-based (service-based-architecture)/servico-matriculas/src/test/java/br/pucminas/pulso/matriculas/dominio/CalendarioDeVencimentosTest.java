package br.pucminas.pulso.matriculas.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarioDeVencimentosTest {

    @Test
    @DisplayName("T01: matrícula criada em 31/01 vence todo dia 28")
    void t01CriadaNoDia31VenceNoDia28() {
        LocalDate inicio = LocalDate.of(2027, 1, 31);
        int dia = CalendarioDeVencimentos.diaDeVencimento(inicio);

        assertThat(dia).isEqualTo(28);
        assertThat(CalendarioDeVencimentos.vencimento(inicio, dia, 2, List.of())).isEqualTo("2027-02-28");
        assertThat(CalendarioDeVencimentos.vencimento(inicio, dia, 3, List.of())).isEqualTo("2027-03-28");
    }

    @Test
    @DisplayName("RN03: as mensalidades da Marina vencem no dia 10, e a primeira na própria adesão")
    void vencimentosDaSecao15() {
        LocalDate inicio = LocalDate.of(2026, 11, 10);

        assertThat(CalendarioDeVencimentos.vencimento(inicio, 10, 1, List.of())).isEqualTo("2026-11-10");
        assertThat(CalendarioDeVencimentos.vencimento(inicio, 10, 2, List.of())).isEqualTo("2026-12-10");
        assertThat(CalendarioDeVencimentos.vencimento(inicio, 10, 3, List.of())).isEqualTo("2027-01-10");
    }

    @Test
    @DisplayName("RN04: um congelamento só empurra os vencimentos que vêm depois do seu início")
    void congelamentoSoEmpurraOsVencimentosSeguintes() {
        LocalDate inicio = LocalDate.of(2026, 11, 10);
        List<Periodo> congelamentos = List.of(new Periodo(LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 3)));

        assertThat(CalendarioDeVencimentos.vencimento(inicio, 10, 2, congelamentos)).isEqualTo("2026-12-10");
        assertThat(CalendarioDeVencimentos.vencimento(inicio, 10, 3, congelamentos)).isEqualTo("2027-01-25");
    }
}
