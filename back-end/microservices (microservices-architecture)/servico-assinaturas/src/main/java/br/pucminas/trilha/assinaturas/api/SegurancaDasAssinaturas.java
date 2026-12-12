package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Section 9.1: students for their own subscriptions and purchases, the HMAC for the webhook, the service account
 * for the access query. Ownership is checked again by the use cases with the token's {@code sub}. */
@Configuration
public class SegurancaDasAssinaturas {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.POST, "/api/v1/pagamentos/webhook").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/acessos").hasRole(Perfis.SERVICO)
                        .requestMatchers("/api/v1/assinaturas/**", "/api/v1/assinaturas", "/api/v1/compras",
                                "/api/v1/compras/**").hasRole(Perfis.ALUNO)
                        .anyRequest().denyAll())
                .build();
    }
}
