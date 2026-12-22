package br.pucminas.largada.plataforma.documentacao;

import br.pucminas.largada.plataforma.seguranca.ChavesDeCanal;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * The OpenAPI document of a service, for the services that add springdoc. Every document lives under the public
 * route of its service, because the entrance only forwards those prefixes; the Swagger UI of any service lists all.
 */
@AutoConfiguration
@ConditionalOnWebApplication
@ConditionalOnClass(name = "org.springdoc.core.configuration.SpringDocConfiguration")
public class DocumentacaoDaApi {

    private static final String CHAVE = "chave-de-canal";

    @Bean
    @ConditionalOnMissingBean
    OpenAPI documentacao(@Value("${spring.application.name}") String servico) {
        return new OpenAPI()
                .info(new Info().title("Largada: " + servico).version("1")
                        .description("Rotas do corredor são públicas. Organizador, cronometrista e fotógrafo "
                                + "enviam a chave do canal no cabeçalho " + ChavesDeCanal.CABECALHO + " (Authorize)."))
                // Relative: the page and the API share the origin of the entrance, whatever host it has.
                .addServersItem(new Server().url("/"))
                .components(new Components().addSecuritySchemes(CHAVE, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(ChavesDeCanal.CABECALHO)))
                .addSecurityItem(new SecurityRequirement().addList(CHAVE));
    }
}
