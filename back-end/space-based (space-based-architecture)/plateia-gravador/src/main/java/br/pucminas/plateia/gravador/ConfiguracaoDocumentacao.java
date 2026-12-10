package br.pucminas.plateia.gravador;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The report's API description, shown in the units' Swagger UI through Nginx. */
@Configuration
public class ConfiguracaoDocumentacao {

    @Bean
    OpenAPI documentacao() {
        return new OpenAPI()
                .info(new Info().title("Plateia · relatório (gravador, lido do banco)").version("0.1.0"))
                .addServersItem(new Server().url("/").description("Nginx (grade de mensagens)"))
                .components(new Components().addSecuritySchemes("produtora", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-Chave-Produtora")))
                .addSecurityItem(new SecurityRequirement().addList("produtora"));
    }
}
