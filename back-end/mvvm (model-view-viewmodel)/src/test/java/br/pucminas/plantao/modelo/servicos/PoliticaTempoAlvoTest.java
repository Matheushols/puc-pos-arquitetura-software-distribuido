package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.Situacao;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Cor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static br.pucminas.plantao.modelo.Exemplos.as;
import static br.pucminas.plantao.modelo.Exemplos.classificado;
import static org.assertj.core.api.Assertions.assertThat;

class PoliticaTempoAlvoTest {

    private final PoliticaTempoAlvo politica = new PoliticaTempoAlvo(80);

    @ParameterizedTest(name = "{0} há {1} min: {2}")
    @CsvSource({
            "LARANJA, 7, NO_PRAZO",
            "LARANJA, 8, ATENCAO",
            "LARANJA, 10, ATENCAO",
            "LARANJA, 11, FORA_DO_PRAZO",
            "VERDE, 95, NO_PRAZO",
            "VERDE, 96, ATENCAO",
            "AZUL, 132, NO_PRAZO"})
    @DisplayName("T01 a T04: situação pela porcentagem do tempo-alvo")
    void situacao(Cor cor, long minutos, Situacao esperada) {
        assertThat(politica.situacao(cor, minutos)).isEqualTo(esperada);
    }

    @Test
    @DisplayName("T03: laranja há 11 min precisa de reavaliação; depois de reavaliado, não mais")
    void t03Reavaliacao() {
        Atendimento p11 = classificado("P11", Cor.LARANJA, "20:15");

        assertThat(politica.precisaReavaliar(p11, as("20:25"))).isFalse();
        assertThat(politica.precisaReavaliar(p11, as("20:26"))).isTrue();

        p11.reclassificar(Cor.LARANJA, "sinais estáveis, mantém laranja", "Enf. Paula", as("20:27"));
        assertThat(politica.precisaReavaliar(p11, as("20:30"))).isFalse();
    }

    @Test
    @DisplayName("Menos grave: com o novo alvo mais longo, o alerta volta quando ele estoura")
    void menosGraveVoltaAAlertarNoNovoAlvo() {
        Atendimento p04 = classificado("P04", Cor.LARANJA, "19:10");
        p04.reclassificar(Cor.AMARELO, "dor controlada", "Enf. Paula", as("19:22"));

        assertThat(politica.precisaReavaliar(p04, as("19:30"))).isFalse();
        assertThat(politica.precisaReavaliar(p04, as("20:11"))).isTrue();
    }
}
