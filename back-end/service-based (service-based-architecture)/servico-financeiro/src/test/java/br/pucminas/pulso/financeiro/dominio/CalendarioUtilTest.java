package br.pucminas.pulso.financeiro.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarioUtilTest {

    @Test
    @DisplayName("RN17: vencimento no domingo, 10/01/2027, só atrasa a partir da segunda, 11/01")
    void domingoVaiParaSegunda() {
        assertThat(CalendarioUtil.inicioAtraso(LocalDate.of(2027, 1, 10))).isEqualTo("2027-01-11");
    }

    @Test
    @DisplayName("RN17: vencimento em dia útil não muda (quinta, 10/12/2026)")
    void diaUtilNaoMuda() {
        assertThat(CalendarioUtil.inicioAtraso(LocalDate.of(2026, 12, 10))).isEqualTo("2026-12-10");
    }

    @Test
    @DisplayName("RN17: feriado nacional numa sexta empurra para a segunda (Natal de 2026)")
    void feriadoNaSexta() {
        assertThat(CalendarioUtil.inicioAtraso(LocalDate.of(2026, 12, 25))).isEqualTo("2026-12-28");
    }

    @Test
    @DisplayName("A Sexta-feira Santa é calculada pela Páscoa: 26/03/2027")
    void sextaFeiraSanta() {
        assertThat(CalendarioUtil.pascoa(2027)).isEqualTo("2027-03-28");
        assertThat(CalendarioUtil.diaUtil(LocalDate.of(2027, 3, 26))).isFalse();
        assertThat(CalendarioUtil.diaUtil(LocalDate.of(2027, 3, 25))).isTrue();
    }

    @Test
    @DisplayName("20 de novembro é feriado nacional")
    void consciencciaNegra() {
        assertThat(CalendarioUtil.feriadoNacional(LocalDate.of(2026, 11, 20))).isTrue();
    }
}
