package br.pucminas.rotaviva.painel;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.grpc.ChannelCredentials;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.TlsChannelCredentials;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
class ConfiguracaoPainel {

    static final String ESQUEMA_TOKEN = "token";

    /** One channel to the edge for every call; it connects on first use. */
    @Bean(destroyMethod = "shutdownNow")
    ManagedChannel canalDaBorda(PropriedadesPainel propriedades) {
        return Grpc.newChannelBuilder(propriedades.alvo(), credenciais(propriedades)).build();
    }

    @Bean
    OpenAPI documentacao() {
        String descricao = """
                Painel de teste do Rota Viva. Cada rota REST repassa a chamada ao gRPC pela borda (Envoy), \
                com o certificado **painel-central**, e devolve a resposta em JSON com os nomes de campo do .proto.

                Clique em **Authorize** e informe um token de `TOKENS` (sem o prefixo Bearer): \
                `token-paula` (OPERADOR), `token-gestor` (GESTOR) ou `token-sergio` (MOTORISTA:42).

                As rotas de *acompanhamento* escutam o fluxo do servidor pelo tempo pedido e devolvem o que chegou.""";
        return new OpenAPI()
                .info(new Info().title("Rota Viva — painel de teste").version("1.0").description(descricao))
                .components(new Components().addSecuritySchemes(ESQUEMA_TOKEN,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_TOKEN));
    }

    private static ChannelCredentials credenciais(PropriedadesPainel propriedades) {
        if (propriedades.certificado() == null || propriedades.certificado().isBlank()) {
            return InsecureChannelCredentials.create();
        }
        try {
            return TlsChannelCredentials.newBuilder()
                    .keyManager(new File(propriedades.certificado() + ".crt"),
                            new File(propriedades.certificado() + ".key"))
                    .trustManager(new File(propriedades.ca()))
                    .build();
        } catch (IOException e) {
            throw new UncheckedIOException("certificado do painel ilegivel", e);
        }
    }
}
