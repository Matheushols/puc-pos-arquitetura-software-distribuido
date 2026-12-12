package br.pucminas.trilha.repasses.api;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Section 9.1: instructors (only their own, checked in the controller) and admins. A student gets 403 (T20). */
@Configuration
public class SegurancaDosRepasses {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.POST, "/api/v1/repasses/*/fechamento").hasRole(Perfis.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/v1/repasses/*")
                        .hasAnyRole(Perfis.INSTRUTOR, Perfis.ADMIN)
                        .anyRequest().denyAll())
                .build();
    }
}
