package br.pucminas.rotaviva.monitoramento.regras;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.monitoramento.regras.CalculadoraJornada.Evento;
import br.pucminas.rotaviva.monitoramento.regras.CalculadoraJornada.TipoEvento;

/** RN08 and RN09 (T09 to T12) and the timeline of section 16.6. */
class CalculadoraJornadaTest {

    private static final RegraDeJornada REGRA = new RegraDeJornada(Duration.ofMinutes(330), Duration.ofMinutes(15),
            Duration.ofMinutes(30), 5);
    private final CalculadoraJornada calculadora = new CalculadoraJornada(REGRA);

    /** Positions every 10 s, local time of the example, applying the speed of each moment. */
    private final class Viagem {
        private EstadoJornada estado = EstadoJornada.inicial();
        private final List<Evento> eventos = new ArrayList<>();
        private final List<LocalTime> quando = new ArrayList<>();
        private LocalTime agora;

        Viagem(LocalTime inicio) {
            agora = inicio;
            registrar(80);
        }

        Viagem ate(LocalTime fim, int velocidade) {
            while (agora.isBefore(fim)) {
                agora = agora.plusSeconds(10);
                registrar(velocidade);
            }
            return this;
        }

        private void registrar(int velocidade) {
            var resultado = calculadora.registrar(estado, instante(agora), velocidade);
            estado = resultado.estado();
            resultado.eventos().forEach(evento -> {
                eventos.add(evento);
                quando.add(agora);
            });
        }
    }

    @Test
    void paradaDeDezMinutosNaoZera() {
        // T09: section 16.3
        Viagem viagem = new Viagem(LocalTime.of(6, 0))
                .ate(LocalTime.of(8, 39, 50), 80)
                .ate(LocalTime.of(8, 49, 50), 0)
                .ate(LocalTime.of(8, 50), 80);

        assertThat(viagem.estado.direcaoContinua()).isEqualTo(Duration.ofMinutes(160));
        assertThat(viagem.eventos).isEmpty();
    }

    @Test
    void paradaDeTrintaMinutosZera() {
        // T10
        Viagem viagem = new Viagem(LocalTime.of(6, 0))
                .ate(LocalTime.of(7, 59, 50), 80)
                .ate(LocalTime.of(8, 29, 50), 0);
        assertThat(viagem.estado.direcaoContinua()).isEqualTo(Duration.ofMinutes(120));

        viagem.ate(LocalTime.of(8, 30), 0);

        assertThat(viagem.estado.direcaoContinua()).isZero();
        assertThat(viagem.eventos).extracting(Evento::tipo).containsExactly(TipoEvento.PAUSA_CUMPRIDA);
    }

    @Test
    void avisoAsCincoHorasEQuinze() {
        // T11
        Viagem viagem = new Viagem(LocalTime.of(6, 0)).ate(LocalTime.of(11, 15), 80);

        assertThat(viagem.eventos).containsExactly(new Evento(TipoEvento.AVISO, Duration.ofMinutes(15)));
        assertThat(viagem.quando).containsExactly(LocalTime.of(11, 15));
    }

    @Test
    void limiteAsCincoHorasETrinta() {
        // T12
        Viagem viagem = new Viagem(LocalTime.of(6, 0)).ate(LocalTime.of(11, 30), 80);

        assertThat(viagem.eventos).extracting(Evento::tipo).containsExactly(TipoEvento.AVISO, TipoEvento.LIMITE);
        assertThat(viagem.quando).containsExactly(LocalTime.of(11, 15), LocalTime.of(11, 30));
    }

    @Test
    void contagemAVitoriaComAParadaParaAbastecerEAPausaNoPosto() {
        // Section 16.6: 2h40 at 08:40, 5h15 at 11:25 (warning), 5h28 at 11:38, zero at 12:08.
        Viagem viagem = new Viagem(LocalTime.of(6, 0))
                .ate(LocalTime.of(8, 39, 50), 80)
                .ate(LocalTime.of(8, 49, 50), 0)
                .ate(LocalTime.of(11, 25), 80);
        assertThat(viagem.estado.direcaoContinua()).isEqualTo(Duration.ofMinutes(315));
        assertThat(viagem.eventos).containsExactly(new Evento(TipoEvento.AVISO, Duration.ofMinutes(15)));
        assertThat(viagem.quando).containsExactly(LocalTime.of(11, 25));

        viagem.ate(LocalTime.of(11, 37, 50), 80).ate(LocalTime.of(11, 38), 0);
        assertThat(viagem.estado.direcaoContinua()).isEqualTo(Duration.ofMinutes(328));

        viagem.ate(LocalTime.of(12, 8), 0);

        assertThat(viagem.estado.direcaoContinua()).isZero();
        assertThat(viagem.eventos).extracting(Evento::tipo)
                .containsExactly(TipoEvento.AVISO, TipoEvento.PAUSA_CUMPRIDA)
                .doesNotContain(TipoEvento.LIMITE);
        assertThat(viagem.quando).last().isEqualTo(LocalTime.of(12, 8));
    }

    @Test
    void semParadaOLimiteSeriaAsOnzeEQuarenta() {
        Viagem viagem = new Viagem(LocalTime.of(6, 0))
                .ate(LocalTime.of(8, 39, 50), 80)
                .ate(LocalTime.of(8, 49, 50), 0)
                .ate(LocalTime.of(11, 40), 80);

        assertThat(viagem.eventos).extracting(Evento::tipo).containsExactly(TipoEvento.AVISO, TipoEvento.LIMITE);
        assertThat(viagem.quando).last().isEqualTo(LocalTime.of(11, 40));
    }

    private static Instant instante(LocalTime horaLocal) {
        return horaLocal.atDate(java.time.LocalDate.of(2027, 3, 15)).toInstant(ZoneOffset.ofHours(-3));
    }
}
