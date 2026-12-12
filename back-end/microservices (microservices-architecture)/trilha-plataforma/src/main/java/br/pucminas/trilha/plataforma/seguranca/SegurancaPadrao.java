package br.pucminas.trilha.plataforma.seguranca;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Defense in depth (section 9.1): the gateway validates the token, and each service validates it again and decides
 * what the user may do. This class applies the part that is equal everywhere; each service adds its own rules.
 */
public class SegurancaPadrao {

    private final JwtAuthenticationConverter conversor;
    private final ProblemasDeSeguranca problemas = new ProblemasDeSeguranca();

    public SegurancaPadrao() {
        conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(new PerfisDoKeycloak());
    }

    public HttpSecurity aplicar(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(servidor -> servidor
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversor))
                        .authenticationEntryPoint(problemas)
                        .accessDeniedHandler(problemas))
                .exceptionHandling(erros -> erros.authenticationEntryPoint(problemas).accessDeniedHandler(problemas))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers("/actuator/health/**", "/actuator/prometheus", "/v3/api-docs/**", "/error")
                        .permitAll());
    }
}
