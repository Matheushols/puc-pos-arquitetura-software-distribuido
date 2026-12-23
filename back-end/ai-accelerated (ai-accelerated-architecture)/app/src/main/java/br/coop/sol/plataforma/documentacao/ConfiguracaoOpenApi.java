package br.coop.sol.plataforma.documentacao;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.YearMonth;

/** Swagger UI at /swagger-ui.html. */
@Configuration
class ConfiguracaoOpenApi {

    private static final String BASIC = "basic";

    static {
        SpringDocUtils.getConfig().replaceWithClass(YearMonth.class, String.class);
    }

    @Bean
    OpenAPI documentacaoDoSol() {
        return new OpenAPI()
                .info(new Info().title("Sol").version("v1")
                        .description("Energia solar por assinatura: Adesão, Rateio, Geração, Compensação e cobrança. "
                                + "Em Authorize, use operador, inversores ou o número da unidade consumidora "
                                + "(UC-0001-EXEMPLO), com a SENHA_INICIAL do .env."))
                .components(new Components().addSecuritySchemes(BASIC,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC));
    }
}
