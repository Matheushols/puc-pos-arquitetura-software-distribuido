package br.pucminas.hospeda.api;

import br.pucminas.hospeda.dominio.Parceiro;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OpenAPI generated from the code (springdoc), compared in the build with the reviewed contract in
 * {@code openapi/hospeda-v1.yaml} (section 11.1). The consumer argument comes from the gateway, not from the
 * partner, so it is not a parameter of the contract.
 */
@Configuration
class DocumentacaoDaApi {

    static {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Parceiro.class);
    }

    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("API Hospeda para parceiros (gerado do código)")
                .version("1.4.0"));
    }
}
