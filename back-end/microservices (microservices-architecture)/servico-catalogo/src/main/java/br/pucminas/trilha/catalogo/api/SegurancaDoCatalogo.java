package br.pucminas.trilha.catalogo.api;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Section 9.1: reading is public, editing is for instructors, approving and unpublishing for the administrator. */
@Configuration
public class SegurancaDoCatalogo {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.GET, "/api/v1/cursos/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/cursos/*/aprovacao", "/api/v1/cursos/*/despublicacao")
                        .hasRole(Perfis.ADMIN)
                        .requestMatchers(HttpMethod.POST, "/api/v1/cursos", "/api/v1/cursos/*/publicacao")
                        .hasRole(Perfis.INSTRUTOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/cursos/*").hasRole(Perfis.INSTRUTOR)
                        .anyRequest().denyAll())
                .build();
    }
}
