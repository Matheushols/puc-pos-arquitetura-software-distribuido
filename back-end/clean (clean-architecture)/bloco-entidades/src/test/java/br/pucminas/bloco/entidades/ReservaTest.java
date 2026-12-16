package br.pucminas.bloco.entidades;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.pucminas.bloco.entidades.TempoDoExemplo.BELO_HORIZONTE;
import static br.pucminas.bloco.entidades.TempoDoExemplo.em;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservaTest {

    private static final LocalDate HOJE = LocalDate.of(2027, 1, 5);
    private static final LocalDate SABADO = LocalDate.of(2027, 1, 16);
    private final Unidade apartamento302 = Exemplo.unidade("302", "1/28");

    @Test
    void reservaCom11DiasDeAntecedenciaEhConfirmada() {
        Reserva reserva = reservar(SABADO);

        assertThat(reserva.status()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(reserva.unidade()).isEqualTo(apartamento302.id());
    }

    @Test
    void t13ReservaCom2DiasDeAntecedenciaEhRecusada() {
        assertThatThrownBy(() -> reservar(HOJE.plusDays(2))).isInstanceOf(AntecedenciaInvalida.class);
    }

    @Test
    void antecedenciaVaiDe3A60Dias() {
        assertThat(reservar(HOJE.plusDays(3)).status()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(reservar(HOJE.plusDays(60)).status()).isEqualTo(StatusReserva.CONFIRMADA);
        assertThatThrownBy(() -> reservar(HOJE.plusDays(61))).isInstanceOf(AntecedenciaInvalida.class);
    }

    @Test
    void t16CancelamentoCom49HorasDeAntecedenciaNaoTemCusto() {
        Reserva reserva = reservar(SABADO);

        // The reserved day begins on 16/01 at 00:00; 49 hours before is 13/01 at 23:00.
        assertThat(reserva.cancelar(em("2027-01-13T23:00"), BELO_HORIZONTE)).isEqualTo(ResultadoCancelamento.SEM_CUSTO);
        assertThat(reserva.status()).isEqualTo(StatusReserva.CANCELADA_SEM_CUSTO);
    }

    @Test
    void t17CancelamentoCom47HorasDeAntecedenciaMantemATaxa() {
        Reserva reserva = reservar(SABADO);

        assertThat(reserva.cancelar(em("2027-01-14T01:00"), BELO_HORIZONTE))
                .isEqualTo(ResultadoCancelamento.TAXA_MANTIDA);
        assertThat(reserva.status()).isEqualTo(StatusReserva.CANCELADA_COM_TAXA);
    }

    @Test
    void reservaCanceladaNaoPodeSerCanceladaDeNovo() {
        Reserva reserva = reservar(SABADO);
        reserva.cancelar(em("2027-01-06T10:00"), BELO_HORIZONTE);

        assertThatThrownBy(() -> reserva.cancelar(em("2027-01-06T11:00"), BELO_HORIZONTE))
                .isInstanceOf(ReservaNaoCancelavel.class);
    }

    @Test
    void reservaConfirmadaViraRealizadaDepoisDoDia() {
        Reserva reserva = reservar(SABADO);

        assertThat(reserva.statusEm(SABADO)).isEqualTo(StatusReserva.CONFIRMADA);
        assertThat(reserva.statusEm(SABADO.plusDays(1))).isEqualTo(StatusReserva.REALIZADA);
    }

    private Reserva reservar(LocalDate dia) {
        return Reserva.solicitar(ReservaId.novo(), apartamento302, AreaComum.SALAO_FESTAS, dia, HOJE,
                TempoDoExemplo.agora());
    }
}
