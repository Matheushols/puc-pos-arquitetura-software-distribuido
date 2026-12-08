package br.pucminas.pulso.pontaaponta;

import br.pucminas.pulso.banco.Servico;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every other test hands the services a test clock, which hides the beans that only exist in production.
 * Here each service starts with its own configuration only, as in its container.
 */
class SobeComoEmProducaoTest {

    @Test
    @DisplayName("Os quatro serviços sobem sem nada de teste e respondem saudáveis")
    void sobemSaudaveis() {
        try (Pulso pulso = Pulso.subirComoEmProducao()) {
            for (Servico servico : Servico.values()) {
                Resposta saude = pulso.get(servico, "/actuator/health");
                assertThat(saude.texto("status")).as(servico.name()).isEqualTo("UP");
            }
        }
    }
}
