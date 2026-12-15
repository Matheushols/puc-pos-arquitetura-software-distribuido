package br.pucminas.chave.plataforma.documentacao;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Swagger UI at /swagger-ui.html. Every call goes with HTTP Basic: "Authorize" takes one of the sample users and
 * SENHA_INICIAL. The value objects appear as the JSON they become (a number, a UUID, "2027-01").
 */
@Configuration
class ConfiguracaoOpenApi {

    private static final String BASIC = "basic";

    static {
        SpringDocUtils.getConfig()
                .replaceWithClass(Dinheiro.class, BigDecimal.class)
                .replaceWithClass(Competencia.class, String.class)
                .replaceWithClass(PessoaId.class, UUID.class)
                .replaceWithClass(AnuncioId.class, UUID.class)
                .replaceWithClass(ContratoId.class, UUID.class);
    }

    @Bean
    OpenAPI documentacaoDaChave() {
        return new OpenAPI()
                .info(new Info().title("Chave").version("v1")
                        .description("Plataforma de aluguel residencial: Anúncios, Locação, Financeiro e Vistorias. "
                                + "Use Authorize com antonio, carla, marina (analista), paulo (vistoriador) ou "
                                + "operacao e a SENHA_INICIAL do .env."))
                .components(new Components().addSecuritySchemes(BASIC,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC));
    }
}
