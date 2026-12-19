package br.pucminas.martelo.seguranca;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** REST with the Keycloak token. /ws is open here because the ticket is checked in the handshake. */
@Configuration
class ConfiguracaoSeguranca {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> { })
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers("/ws", "/actuator/health/**", "/actuator/prometheus").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/tiquetes-ws").authenticated()
                        .requestMatchers("/api/leiloes/*/habilitacoes/minha").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/leiloes/*/habilitacoes").hasRole("comprador")
                        .requestMatchers("/api/leiloes/*/habilitacoes/**").hasRole(Identidade.OPERADOR)
                        .requestMatchers("/api/leiloes/*/lotes/*/lances", "/api/leiloes/*/arremates")
                        .hasAnyRole(Identidade.OPERADOR, Identidade.LEILOEIRO)
                        .requestMatchers(HttpMethod.POST, "/api/leiloes/*/lotes/*/repasse")
                        .hasRole(Identidade.LEILOEIRO)
                        .requestMatchers(HttpMethod.GET, "/api/leiloes/**").permitAll()
                        .requestMatchers("/api/leiloes/**").hasRole(Identidade.OPERADOR)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(servidor -> servidor.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(conversor())))
                .build();
    }

    @Bean
    CorsConfigurationSource origensDoSite(@Value("${martelo.tempo-real.origens}") List<String> origens) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origens);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT"));
        cors.setAllowedHeaders(List.of("authorization", "content-type"));
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", cors);
        return fonte;
    }

    private static JwtAuthenticationConverter conversor() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(ConfiguracaoSeguranca::papeis);
        return conversor;
    }

    private static Collection<GrantedAuthority> papeis(Jwt jwt) {
        return UsuarioDoToken.papeis(jwt).stream()
                .<GrantedAuthority>map(papel -> new SimpleGrantedAuthority("ROLE_" + papel)).toList();
    }

    /** Keycloak puts the realm roles in realm_access.roles. */
    static List<?> papeisDoRealm(Map<String, Object> acesso) {
        return acesso != null && acesso.get("roles") instanceof List<?> papeis ? papeis : List.of();
    }
}
