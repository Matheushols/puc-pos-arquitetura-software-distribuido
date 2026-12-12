package br.pucminas.navalha.modelo.servicos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.FUSO;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.as;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.intervalo;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.marcos;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.rafael;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.t;
import static br.pucminas.navalha.modelo.servicos.SabadoNaEsquina.thiago;
import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraHorariosTest {

    private static final Duration CORTE = Duration.ofMinutes(30);
    private static final Duration CORTE_E_BARBA = Duration.ofMinutes(50);
    /** 08:00 plus the 1 hour minimum notice of RN03. */
    private static final Instant NOVE_HORAS = as("09:00");

    private final CalculadoraHorarios calculadora = new CalculadoraHorarios();

    @Test
    @DisplayName("T01: corte + barba com o Rafael no sábado não tem horário")
    void rafaelSemHorarioParaCorteEBarba() {
        assertThat(calculadora.livres(rafael(), CORTE_E_BARBA, NOVE_HORAS)).isEmpty();
    }

    @Test
    @DisplayName("T02: corte + barba com o Thiago às 13:00 e 13:10")
    void thiagoCorteEBarba() {
        assertThat(calculadora.livres(thiago(), CORTE_E_BARBA, NOVE_HORAS)).containsExactly(t("13:00"), t("13:10"));
    }

    @Test
    @DisplayName("T03: corte + barba com o Marcos às 12:10, terminando exatamente no início da pausa")
    void marcosTerminaNoInicioDaPausa() {
        assertThat(calculadora.livres(marcos(), CORTE_E_BARBA, NOVE_HORAS)).containsExactly(t("12:10"));
    }

    @Test
    @DisplayName("T04: corte com o Marcos às 13:20 só oferece horários a partir das 14:20")
    void antecedenciaCortaOsHorariosDaManha() {
        Instant agoraMaisUmaHora = as("13:20").plus(Duration.ofHours(1));

        assertThat(calculadora.livres(marcos(), CORTE, agoraMaisUmaHora))
                .containsExactly(t("14:30"), t("14:40"), t("16:30"), t("17:30"));
    }

    @Test
    @DisplayName("T05: domingo, sem jornada, não tem horário")
    void diaSemJornada() {
        DiaDeTrabalho domingo = new DiaDeTrabalho(LocalDate.of(2026, 12, 20), FUSO, Optional.empty(), List.of());

        assertThat(calculadora.livres(domingo, CORTE, NOVE_HORAS)).isEmpty();
    }

    @Test
    @DisplayName("T06: um bloqueio das 15:00 às 16:00 tira os horários de dentro dele")
    void bloqueioTiraHorarios() {
        assertThat(calculadora.livres(rafael(), CORTE, NOVE_HORAS)).contains(t("15:20"), t("15:30"));

        List<LocalTime> comBloqueio = calculadora.livres(rafael(intervalo("15:00", "16:00")), CORTE, NOVE_HORAS);

        assertThat(comBloqueio).containsExactly(t("13:50"), t("14:00"));
    }

    @Test
    @DisplayName("Seção 16.2: horários de corte dos três barbeiros")
    void horariosDeCorteDoExemplo() {
        assertThat(calculadora.livres(rafael(), CORTE, NOVE_HORAS))
                .containsExactly(t("13:50"), t("14:00"), t("15:20"), t("15:30"));
        assertThat(calculadora.livres(thiago(), CORTE, NOVE_HORAS))
                .containsExactly(t("11:50"), t("12:00"), t("13:00"), t("13:10"), t("13:20"), t("13:30"));
        assertThat(calculadora.livres(marcos(), CORTE, NOVE_HORAS))
                .containsExactly(t("12:10"), t("12:20"), t("12:30"), t("14:30"), t("14:40"), t("16:30"), t("17:30"));
    }

    @Test
    @DisplayName("RN01: uma jornada que começa fora da grade começa no próximo múltiplo de 10 minutos")
    void jornadaForaDaGrade() {
        DiaDeTrabalho dia = new DiaDeTrabalho(SabadoNaEsquina.SABADO, FUSO,
                Optional.of(JornadaDoDia.semPausa(t("09:05"), t("10:00"))), List.of());

        assertThat(calculadora.livres(dia, CORTE, NOVE_HORAS)).containsExactly(t("09:10"), t("09:20"), t("09:30"));
    }
}
