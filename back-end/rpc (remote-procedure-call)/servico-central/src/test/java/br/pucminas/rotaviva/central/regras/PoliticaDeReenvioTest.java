package br.pucminas.rotaviva.central.regras;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.central.regras.PoliticaDeReenvio.Decisao;

class PoliticaDeReenvioTest {

    private static final Instant ENVIO = Instant.parse("2027-03-15T14:26:00Z");
    private final PoliticaDeReenvio politica = new PoliticaDeReenvio(Duration.ofMinutes(5), 3);

    @Test
    void antesDeCincoMinutosAguarda() {
        assertThat(politica.decidir(1, ENVIO, ENVIO.plusSeconds(299), true)).isEqualTo(Decisao.AGUARDAR);
    }

    @Test
    void comCincoMinutosReenvia() {
        assertThat(politica.decidir(1, ENVIO, ENVIO.plusSeconds(300), true)).isEqualTo(Decisao.REENVIAR);
        assertThat(politica.decidir(2, ENVIO, ENVIO.plusSeconds(300), true)).isEqualTo(Decisao.REENVIAR);
    }

    @Test
    void depoisDoTerceiroEnvioEscala() {
        assertThat(politica.decidir(3, ENVIO, ENVIO.plusSeconds(300), true)).isEqualTo(Decisao.ESCALAR);
        assertThat(politica.decidir(3, ENVIO, ENVIO.plusSeconds(300), false)).isEqualTo(Decisao.ESCALAR);
    }

    @Test
    void semCanalVoltaAFicarPendente() {
        assertThat(politica.decidir(1, ENVIO, ENVIO.plusSeconds(300), false)).isEqualTo(Decisao.VOLTAR_A_PENDENTE);
    }
}
