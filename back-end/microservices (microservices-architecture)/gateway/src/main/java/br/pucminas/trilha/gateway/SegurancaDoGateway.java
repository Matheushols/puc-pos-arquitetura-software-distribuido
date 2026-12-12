package br.pucminas.trilha.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Section 9.1. The gateway checks the token and the profile of each route; every service checks both again and
 * decides about ownership (defense in depth). Internal routes such as /api/v1/acessos are never exposed.
 */
@Configuration
public class SegurancaDoGateway {

    static final String ALUNO = "aluno";
    static final String INSTRUTOR = "instrutor";
    static final String ADMIN = "admin";

    @Bean
    SecurityWebFilterChain seguranca(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .cors(cors -> { })
                .authorizeExchange(rotas -> rotas
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/prometheus").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/busca", "/api/v1/busca/**").permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/v1/pagamentos/webhook").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/certificados/verificar/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/avaliacoes/**").permitAll()
                        .pathMatchers(HttpMethod.PUT, "/api/v1/cursos/*/avaliacao").hasRole(ALUNO)
                        .pathMatchers(HttpMethod.GET, "/api/v1/cursos", "/api/v1/cursos/**").permitAll()
                        .pathMatchers("/api/v1/cursos", "/api/v1/cursos/**").hasAnyRole(INSTRUTOR, ADMIN)
                        .pathMatchers("/api/v1/assinaturas", "/api/v1/assinaturas/**", "/api/v1/compras",
                                "/api/v1/compras/**").hasRole(ALUNO)
                        .pathMatchers("/api/v1/matriculas", "/api/v1/matriculas/**", "/api/v1/progresso",
                                "/api/v1/progresso/**").hasRole(ALUNO)
                        .pathMatchers("/api/v1/certificados/**").hasRole(ALUNO)
                        .pathMatchers(HttpMethod.POST, "/api/v1/avaliacoes/**").hasRole(ADMIN)
                        .pathMatchers("/api/v1/repasses/**").hasAnyRole(INSTRUTOR, ADMIN)
                        .anyExchange().denyAll())
                .oauth2ResourceServer(recurso -> recurso
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(SegurancaDoGateway::autenticacao))
                        .authenticationEntryPoint(SegurancaDoGateway::naoAutenticado)
                        .accessDeniedHandler(SegurancaDoGateway::negado))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(SegurancaDoGateway::naoAutenticado)
                        .accessDeniedHandler(SegurancaDoGateway::negado))
                .build();
    }

    /** Signature by the realm keys, issuer and audience trilha-api, as the services do. */
    @Bean
    ReactiveJwtDecoder decodificador(GatewayProperties propriedades) {
        NimbusReactiveJwtDecoder decodificador = NimbusReactiveJwtDecoder.withJwkSetUri(propriedades.jwkSetUri())
                .build();
        decodificador.setJwtValidator(validacao(propriedades.emissor(), propriedades.publico()));
        return decodificador;
    }

    static OAuth2TokenValidator<Jwt> validacao(String emissor, String publico) {
        OAuth2TokenValidator<Jwt> doPublico = jwt -> jwt.getAudience() != null && jwt.getAudience().contains(publico)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Público inválido.", null));
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(emissor), doPublico);
    }

    /** Keycloak puts the realm roles in realm_access.roles. */
    static Mono<AbstractAuthenticationToken> autenticacao(Jwt jwt) {
        return Mono.just(new JwtAuthenticationToken(jwt, perfis(jwt), jwt.getSubject()));
    }

    @SuppressWarnings("unchecked")
    static Collection<GrantedAuthority> perfis(Jwt jwt) {
        Object acesso = jwt.getClaims().get("realm_access");
        if (!(acesso instanceof Map<?, ?> mapa) || !(mapa.get("roles") instanceof List<?> perfis)) {
            return List.of();
        }
        return ((List<Object>) perfis).stream()
                .map(perfil -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + perfil))
                .toList();
    }

    private static Mono<Void> naoAutenticado(ServerWebExchange troca, AuthenticationException erro) {
        return Problemas.responder(troca, HttpStatus.UNAUTHORIZED, "Não autenticado",
                "Envie um token válido do Keycloak no cabeçalho Authorization.");
    }

    private static Mono<Void> negado(ServerWebExchange troca, AccessDeniedException erro) {
        return Problemas.responder(troca, HttpStatus.FORBIDDEN, "Acesso negado",
                "O seu perfil não permite esta operação.");
    }
}
