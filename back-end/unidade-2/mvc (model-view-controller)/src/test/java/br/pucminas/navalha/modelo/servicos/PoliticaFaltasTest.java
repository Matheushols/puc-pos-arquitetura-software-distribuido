package br.pucminas.navalha.modelo.servicos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PoliticaFaltasTest {

    private static final Instant AGORA = Instant.parse("2026-12-19T12:30:00Z");

    private final PoliticaFaltas politica = new PoliticaFaltas(3, 90, 30);

    @Test
    @DisplayName("T14: 3 faltas em 90 dias exigem sinal de 30%, R$ 22,50 num corte + barba")
    void tresFaltasExigemSinal() {
        List<Instant> faltas = List.of(diasAtras(70), diasAtras(35), diasAtras(14));

        assertThat(politica.exigeSinal(faltas, AGORA)).isTrue();
        assertThat(politica.valorSinal(new BigDecimal("75.00"))).isEqualByComparingTo("22.50");
        assertThat(politica.valorSinal(new BigDecimal("50.00"))).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("T15: com a falta mais antiga há 91 dias, não há sinal")
    void faltaForaDaJanelaNaoConta() {
        List<Instant> faltas = List.of(diasAtras(91), diasAtras(35), diasAtras(14));

        assertThat(politica.exigeSinal(faltas, AGORA)).isFalse();
    }

    @Test
    @DisplayName("RN09: duas faltas não bastam; a falta de exatamente 90 dias atrás ainda conta")
    void limiteDaJanela() {
        assertThat(politica.exigeSinal(List.of(diasAtras(35), diasAtras(14)), AGORA)).isFalse();
        assertThat(politica.exigeSinal(List.of(diasAtras(90), diasAtras(35), diasAtras(14)), AGORA)).isTrue();
    }

    private static Instant diasAtras(int dias) {
        return AGORA.minus(Duration.ofDays(dias));
    }
}
