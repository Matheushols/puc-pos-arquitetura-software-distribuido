package br.pucminas.balcao.lojas.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/** Section 13.2: the gateway checks the token, and the service checks it again. The store directory is public. */
@Configuration
class Seguranca {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter papeis = new JwtAuthenticationConverter();
        papeis.setJwtGrantedAuthoritiesConverter(
                token -> List.of(new SimpleGrantedAuthority("ROLE_" + token.getClaimAsString("papel"))));
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras.requestMatchers("/health/**", "/prometheus").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/lojas").permitAll()
                        .anyRequest().hasAnyRole("BALCONISTA", "FARMACEUTICO"))
                .oauth2ResourceServer(servidor -> servidor.jwt(jwt -> jwt.jwtAuthenticationConverter(papeis)))
                .build();
    }
}
