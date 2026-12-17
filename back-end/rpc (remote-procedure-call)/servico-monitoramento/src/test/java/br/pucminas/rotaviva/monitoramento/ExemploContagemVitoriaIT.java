package br.pucminas.rotaviva.monitoramento;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.monitoramento.v1.Alerta;
import br.pucminas.rotaviva.monitoramento.v1.FiltroAlertas;
import br.pucminas.rotaviva.monitoramento.v1.Reconhecimento;
import br.pucminas.rotaviva.monitoramento.v1.Severidade;
import br.pucminas.rotaviva.monitoramento.v1.StatusAlerta;
import br.pucminas.rotaviva.monitoramento.v1.TipoAlerta;
import io.grpc.Context;

/** Section 16.5 and 16.6 against the seeded route of truck 1042 in PostGIS. */
class ExemploContagemVitoriaIT extends TesteDoMonitoramento {

    @Test
    void desvioDeRotaChegaAoPainelDaPaulaNaTerceiraPosicaoFora() {
        RELOGIO.definir(hora(10, 5, 31));
        ColetorDeFluxo<Alerta> painel = new ColetorDeFluxo<>();
        Context.CancellableContext chamada = Context.current().withCancellation();
        chamada.run(() -> alertasAssincrono(PAULA).acompanharAlertas(FiltroAlertas.getDefaultInstance(), painel));

        avaliar(posicao(CAMINHAO, hora(10, 5, 0), aoNorteDaRota(620), 60));
        avaliar(posicao(CAMINHAO, hora(10, 5, 10), aoNorteDaRota(1_240), 60));
        avaliar(posicao(CAMINHAO, hora(10, 5, 20), aoNorteDaRota(1_810), 60));
        assertThat(statusDosAlertas(TipoAlerta.DESVIO_DE_ROTA)).isEmpty();

        avaliar(posicao(CAMINHAO, hora(10, 5, 30), aoNorteDaRota(2_390), 60));

        Alerta desvio = painel.esperar(1).getFirst();
        assertThat(desvio.getTipo()).isEqualTo(TipoAlerta.DESVIO_DE_ROTA);
        assertThat(desvio.getSeveridade()).isEqualTo(Severidade.ATENCAO);
        assertThat(desvio.getInstanteMs()).isEqualTo(hora(10, 5, 30).toEpochMilli());
        assertThat(desvio.getDescricao()).startsWith("Desvio de rota: 2.39").contains("m da rota planejada");

        Alerta reconhecido = alertas(PAULA).reconhecerAlerta(Reconhecimento.newBuilder().setAlertaId(desvio.getId()).build());
        assertThat(reconhecido.getStatus()).isEqualTo(StatusAlerta.RECONHECIDO);
        assertThat(reconhecido.getReconhecidoPor()).isEqualTo("paula");

        avaliar(posicao(CAMINHAO, hora(10, 19, 0), aoNorteDaRota(300), 70));

        assertThat(painel.esperar(3)).extracting(Alerta::getStatus)
                .containsExactly(StatusAlerta.ABERTO, StatusAlerta.RECONHECIDO, StatusAlerta.RESOLVIDO);
        chamada.cancel(null);
    }

    @Test
    void distanciasDoExemploSaoAsDaRotaPlanejada() {
        assertThat(distanciaDaRota(aoNorteDaRota(620))).isCloseTo(620, org.assertj.core.data.Offset.offset(5.0));
        assertThat(distanciaDaRota(aoNorteDaRota(2_390))).isCloseTo(2_390, org.assertj.core.data.Offset.offset(5.0));
        assertThat(distanciaDaRota(Ponto.MANHUACU)).isZero();
    }

    @Test
    void jornadaComAvisoAsOnzeEVinteECincoSemLimite() {
        // Section 16.6: positions every 10 s, on the route (no deviation), with the fuel stop and the pause.
        RELOGIO.definir(hora(12, 8, 0));
        Instant instante = hora(6, 0, 0);
        while (!instante.isAfter(hora(12, 8, 0))) {
            avaliar(posicao(CAMINHAO, instante, Ponto.MANHUACU, velocidadeNoExemplo(instante)));
            instante = instante.plusSeconds(10);
        }

        assertThat(statusDosAlertas(TipoAlerta.AVISO_JORNADA)).containsExactly(StatusAlerta.RESOLVIDO);
        assertThat(statusDosAlertas(TipoAlerta.LIMITE_JORNADA)).isEmpty();
        assertThat(descricoes(TipoAlerta.AVISO_JORNADA)).containsExactly(
                "Faltam 15 minutos para o limite de direcao continua do motorista 42");
        Instant aviso = jdbc.sql("SELECT instante FROM alerta WHERE tipo = 'AVISO_JORNADA'")
                .query(java.sql.Timestamp.class).single().toInstant();
        assertThat(aviso).isEqualTo(hora(11, 25, 0));
        int restante = jdbc.sql("SELECT restante_jornada_s FROM alerta WHERE tipo = 'AVISO_JORNADA'")
                .query(Integer.class).single();
        assertThat(restante).isEqualTo(900);
        assertThat(jdbc.sql("SELECT direcao_continua_s FROM jornada_estado WHERE motorista_id = 42")
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT direcao_total_s FROM jornada_dia WHERE motorista_id = 42")
                .query(Integer.class).single()).isEqualTo((int) Duration.ofMinutes(328).toSeconds());
    }

    @Test
    void posicaoComVinteECincoHorasDeAtrasoNaoGeraAlerta() {
        // T13
        RELOGIO.definir(hora(10, 5, 0).plus(Duration.ofHours(25)));

        for (int n = 0; n < 4; n++) {
            avaliar(posicao(CAMINHAO, hora(10, 5, 10 * n), aoNorteDaRota(2_000), 60));
        }

        assertThat(statusDosAlertas(TipoAlerta.DESVIO_DE_ROTA)).isEmpty();
    }

    private static int velocidadeNoExemplo(Instant instante) {
        LocalTime hora = LocalTime.ofInstant(instante, ZoneOffset.ofHours(-3));
        boolean abastecendo = !hora.isBefore(LocalTime.of(8, 40)) && hora.isBefore(LocalTime.of(8, 50));
        boolean emPausa = !hora.isBefore(LocalTime.of(11, 38));
        return abastecendo || emPausa ? 0 : 80;
    }

    private static Instant hora(int hora, int minuto, int segundo) {
        return LocalTime.of(hora, minuto, segundo).atDate(java.time.LocalDate.of(2027, 3, 15))
                .toInstant(ZoneOffset.ofHours(-3));
    }
}
