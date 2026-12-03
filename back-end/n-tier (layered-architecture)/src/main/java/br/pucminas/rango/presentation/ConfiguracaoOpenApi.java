package br.pucminas.rango.presentation;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracaoOpenApi {

    @Bean
    OpenAPI documentacaoRango() {
        return new OpenAPI().info(new Info()
                .title("Rango API")
                .version("v1")
                .description("Marketplace de delivery de comida em arquitetura de camadas. "
                        + "Erros seguem o Problem Details (RFC 9457); valores monetários são calculados no servidor."));
    }
}
