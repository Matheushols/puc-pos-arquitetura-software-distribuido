package br.pucminas.rotaviva.simulador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.telemetria.v1.Posicao;

class RotaTest {

    private final Rota rota = Rota.CONTAGEM_A_VITORIA;

    @Test
    void rotaDoExemploTemCercaDe412Km() {
        assertThat(rota.comprimentoM() / 1_000).isCloseTo(412, within(2.0));
    }

    @Test
    void comecaNoCentroDeDistribuicaoETerminaEmVitoria() {
        assertThat(rota.em(0, true).latitude()).isCloseTo(-19.9321, within(1e-6));
        assertThat(rota.em(rota.comprimentoM(), true).longitude()).isCloseTo(-40.3128, within(1e-4));
    }

    @Test
    void dezSegundosA80KmhSao222Metros() {
        Caminhao caminhao = new Caminhao(1042, rota, 0, true);
        Posicao saida = caminhao.andar(Duration.ZERO, Instant.EPOCH, false);
        Posicao depois = caminhao.andar(Duration.ofSeconds(10), Instant.EPOCH.plusSeconds(10), false);

        assertThat(distancia(saida, depois)).isCloseTo(222, within(1.0));
        assertThat(depois.getOdometroM() - saida.getOdometroM()).isEqualTo(222);
    }

    @Test
    void desviadoFicaA2400MetrosDaRota() {
        Rota.Ponto naRota = rota.em(250_000, true);
        Rota.Ponto fora = naRota.aoLado(Caminhao.DESVIO_M);

        assertThat(Rota.distancia(new double[] { naRota.latitude(), naRota.longitude() },
                new double[] { fora.latitude(), fora.longitude() })).isCloseTo(2_400, within(1.0));
        assertThat(fora.latitude()).isGreaterThan(naRota.latitude());
    }

    @Test
    void noFimDaRotaOCaminhaoVolta() {
        Caminhao caminhao = new Caminhao(1001, rota, rota.comprimentoM() - 100, true);

        Posicao virou = caminhao.andar(Duration.ofSeconds(10), Instant.EPOCH, false);

        assertThat(virou.getRumoGraus()).isBetween(180, 359);
    }

    private static double distancia(Posicao de, Posicao ate) {
        return Rota.distancia(new double[] { de.getLatitudeE6() / 1e6, de.getLongitudeE6() / 1e6 },
                new double[] { ate.getLatitudeE6() / 1e6, ate.getLongitudeE6() / 1e6 });
    }
}
