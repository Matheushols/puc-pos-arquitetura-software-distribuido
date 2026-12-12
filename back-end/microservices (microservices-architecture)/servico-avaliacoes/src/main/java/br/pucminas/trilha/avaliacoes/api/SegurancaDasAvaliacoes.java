package br.pucminas.trilha.avaliacoes.api;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Section 9.1: public to read, students to write, admins to moderate. */
@Configuration
public class SegurancaDasAvaliacoes {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.GET, "/api/v1/avaliacoes/**").permitAll()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/cursos/*/avaliacao").hasRole(Perfis.ALUNO)
                        .requestMatchers(HttpMethod.POST, "/api/v1/avaliacoes/*/ocultacao").hasRole(Perfis.ADMIN)
                        .anyRequest().denyAll())
                .build();
    }
}
