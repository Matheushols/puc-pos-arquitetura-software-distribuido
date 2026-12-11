package br.pucminas.aval.credito.dominio;

import br.pucminas.aval.api.credito.NivelRisco;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class RegrasDeFraudeTest {

    @Test
    void niveis() {
        assertThat(RegrasDeFraude.avaliar(new BigDecimal("10000"), new BigDecimal("4200"), 0).nivel())
                .isEqualTo(NivelRisco.NORMAL);
        assertThat(RegrasDeFraude.avaliar(new BigDecimal("40000"), new BigDecimal("4200"), 0).nivel())
                .isEqualTo(NivelRisco.ATENCAO);
        assertThat(RegrasDeFraude.avaliar(new BigDecimal("10000"), new BigDecimal("60000"), 2).nivel())
                .isEqualTo(NivelRisco.ATENCAO);
        assertThat(RegrasDeFraude.avaliar(new BigDecimal("10000"), new BigDecimal("4200"), 3).nivel())
                .isEqualTo(NivelRisco.ALTO_RISCO);
    }
}
