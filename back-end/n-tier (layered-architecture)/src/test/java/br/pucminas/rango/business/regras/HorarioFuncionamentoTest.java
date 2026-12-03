package br.pucminas.rango.business.regras;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class HorarioFuncionamentoTest {

    private static final LocalTime DEZOITO = LocalTime.of(18, 0);
    private static final LocalTime DUAS = LocalTime.of(2, 0);

    private final HorarioFuncionamento horario = new HorarioFuncionamento(ZoneId.of("America/Sao_Paulo"));

    @ParameterizedTest(name = "18:00 às 02:00, às {0} aberto = {1}")
    @CsvSource({
            "01:59, true",  // T01
            "02:00, false", // T02
            "01:30, true",
            "17:59, false",
            "18:00, true",
            "23:59, true",
            "12:00, false"
    })
    void intervaloQueCruzaAMeiaNoite(LocalTime hora, boolean esperado) {
        assertThat(horario.estaAberto(DEZOITO, DUAS, false, hora)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "11:00 às 15:00, às {0} aberto = {1}")
    @CsvSource({"10:59, false", "11:00, true", "14:59, true", "15:00, false"})
    void intervaloNoMesmoDia(LocalTime hora, boolean esperado) {
        assertThat(horario.estaAberto(LocalTime.of(11, 0), LocalTime.of(15, 0), false, hora)).isEqualTo(esperado);
    }

    @Test
    void restaurantePausadoDentroDoHorarioEstaFechado() { // T03
        assertThat(horario.estaAberto(DEZOITO, DUAS, true, LocalTime.of(20, 0))).isFalse();
    }

    @Test
    void mesmaHoraDeAberturaEFechamentoSignificaAbertoODiaTodo() {
        assertThat(horario.estaAberto(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT, false, LocalTime.NOON)).isTrue();
    }

    @Test
    void converteOInstanteParaOFusoDoRestaurante() {
        Instant duasEMeiaUtc = Instant.parse("2026-12-03T02:30:00Z"); // 23:30 in Sao Paulo

        assertThat(horario.estaAberto(DEZOITO, DUAS, false, duasEMeiaUtc)).isTrue();
        assertThat(horario.estaAberto(LocalTime.of(11, 0), LocalTime.of(15, 0), false, duasEMeiaUtc)).isFalse();
    }
}
