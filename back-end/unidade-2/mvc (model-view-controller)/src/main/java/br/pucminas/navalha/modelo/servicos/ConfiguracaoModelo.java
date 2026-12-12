package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.NavalhaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The plain-Java rules of the model, built with the settings of section 20.4. */
@Configuration
class ConfiguracaoModelo {

    @Bean
    CalculadoraHorarios calculadoraHorarios() {
        return new CalculadoraHorarios();
    }

    @Bean
    PoliticaFaltas politicaFaltas(NavalhaProperties propriedades) {
        return new PoliticaFaltas(propriedades.faltas().limite(), propriedades.faltas().janelaDias(),
                propriedades.sinal().percentual());
    }
}
