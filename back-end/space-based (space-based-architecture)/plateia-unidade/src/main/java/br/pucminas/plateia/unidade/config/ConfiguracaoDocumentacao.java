package br.pucminas.plateia.unidade.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The Swagger of the sale, reached through Nginx. The server is "/", so "Try it out" goes through the messaging
 * grid and lands on any unit, like a real buyer.
 */
@Configuration
public class ConfiguracaoDocumentacao {

    public static final String ADMISSAO = "admissao";
    public static final String PRODUTORA = "produtora";
    public static final String PROVEDOR = "provedor";

    @Bean
    OpenAPI documentacao() {
        return new OpenAPI()
                .info(new Info().title("Plateia · venda (unidades de processamento)").version("0.1.0")
                        .description("""
                                Venda de ingressos baseada em espaços. Fluxo: cadastre o show (chave da produtora), \
                                entre na fila, consulte até ADMITIDO, copie o tokenAdmissao para o Authorize \
                                (admissao), reserve, inicie o pagamento e envie o webhook assinado."""))
                .addServersItem(new Server().url("/").description("Nginx (grade de mensagens)"))
                .components(new Components()
                        .addSecuritySchemes(ADMISSAO, new SecurityScheme().type(SecurityScheme.Type.HTTP)
                                .scheme("bearer").description("tokenAdmissao devolvido pela fila quando ADMITIDO"))
                        .addSecuritySchemes(PRODUTORA, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER).name("X-Chave-Produtora")
                                .description("CHAVE_PRODUTORA do .env"))
                        .addSecuritySchemes(PROVEDOR, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER).name("X-Assinatura")
                                .description("sha256=<HMAC-SHA256 do corpo exato com o SEGREDO_WEBHOOK>")));
    }
}
