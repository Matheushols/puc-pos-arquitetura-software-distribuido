package br.pucminas.pulso.matriculas.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI document of the service. The entry API publishes it in its Swagger UI; the server is "/" so that
 * "Try it out" goes through the entry API, with the API key, like any other client.
 */
@Configuration
public class DocumentacaoApi {

    private static final String CHAVE = "chaveDeApi";

    @Bean
    OpenAPI documentacao() {
        return new OpenAPI()
                .info(new Info().title("Pulso · Matrículas").version("v1").description("Alunos, unidades, planos, matrículas, congelamentos e cancelamento."))
                .addServersItem(new Server().url("/").description("API de entrada"))
                .components(new Components().addSecuritySchemes(CHAVE, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-Api-Key")))
                .addSecurityItem(new SecurityRequirement().addList(CHAVE));
    }
}
