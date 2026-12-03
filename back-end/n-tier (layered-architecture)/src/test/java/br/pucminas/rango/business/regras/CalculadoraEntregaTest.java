package br.pucminas.rango.business.regras;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CalculadoraEntregaTest {

    private static final Coordenada BRASA_BURGER = new Coordenada(-19.9385, -43.9343);
    private static final Coordenada SUSHI_KAZE = new Coordenada(-19.9330, -43.9300);
    private static final Coordenada CANTINA_PAMPULHA = new Coordenada(-19.8580, -43.9680);
    private static final Coordenada PUC = new Coordenada(-19.9228, -43.9925);
    private static final Coordenada PRACA_SETE = new Coordenada(-19.9191, -43.9386);

    private final CalculadoraEntrega calculadora = new CalculadoraEntrega(new BigDecimal("2.0"));

    @Test
    void distanciasDaTabelaDeConferencia() {
        assertThat(arredondada(BRASA_BURGER, PUC)).isEqualByComparingTo("6.33");
        assertThat(arredondada(BRASA_BURGER, PRACA_SETE)).isEqualByComparingTo("2.20");
        assertThat(arredondada(SUSHI_KAZE, PUC)).isEqualByComparingTo("6.63");
        assertThat(arredondada(SUSHI_KAZE, PRACA_SETE)).isEqualByComparingTo("1.79");
        assertThat(arredondada(CANTINA_PAMPULHA, PUC)).isEqualByComparingTo("7.65");
        assertThat(arredondada(CANTINA_PAMPULHA, PRACA_SETE)).isEqualByComparingTo("7.46");
    }

    @Test
    void distanciaEntreOMesmoPontoEZero() {
        assertThat(calculadora.distanciaKm(PUC, PUC)).isCloseTo(0.0, within(1e-9));
    }

    @Test
    void distanciaIgualAoRaioEAceita() { // T04
        assertThat(calculadora.atende(7.0, new BigDecimal("7.00"))).isTrue();
        assertThat(calculadora.atende(7.0001, new BigDecimal("7.00"))).isFalse();
    }

    @Test
    void ateADistanciaIsentaATaxaESoABase() { // T05
        assertThat(calculadora.taxa(1.5, new BigDecimal("5.00"), new BigDecimal("1.20"))).isEqualByComparingTo("5.00");
    }

    @Test
    void taxaUsaADistanciaSemArredondar() { // T06
        double distancia = calculadora.distanciaKm(BRASA_BURGER, PUC); // 6.3295 km

        assertThat(calculadora.taxa(distancia, new BigDecimal("5.00"), new BigDecimal("1.20")))
                .isEqualByComparingTo("10.20");
    }

    @ParameterizedTest(name = "{0} km, base {1}, {2}/km = {3}")
    @CsvSource({
            "2.2035, 5.00, 1.20, 5.24",
            "1.7881, 6.90, 1.50, 6.90",
            "7.6473, 4.00, 1.20, 10.78",
            "7.4571, 4.00, 1.20, 10.55"
    })
    void taxasDaTabelaDeConferencia(double distancia, BigDecimal base, BigDecimal porKm, BigDecimal esperada) {
        assertThat(calculadora.taxa(distancia, base, porKm)).isEqualByComparingTo(esperada);
    }

    private BigDecimal arredondada(Coordenada origem, Coordenada destino) {
        return CalculadoraEntrega.arredondar(calculadora.distanciaKm(origem, destino));
    }
}
