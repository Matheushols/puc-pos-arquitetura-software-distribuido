package br.pucminas.aval.solicitacoes.dominio;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class LimitesTest {

    @Test
    void idadeDe18A75Anos() {
        LocalDate hoje = LocalDate.of(2026, 12, 14);
        assertThat(Limites.idadePermitida(LocalDate.of(2008, 12, 14), hoje)).isTrue();
        assertThat(Limites.idadePermitida(LocalDate.of(2008, 12, 15), hoje)).isFalse();
        assertThat(Limites.idadePermitida(LocalDate.of(1951, 1, 1), hoje)).isTrue();
        assertThat(Limites.idadePermitida(LocalDate.of(1950, 12, 14), hoje)).isFalse();
    }
}
