package br.pucminas.trilha.aprendizado.api;

import br.pucminas.trilha.plataforma.seguranca.Perfis;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Section 9.1: only students; the use cases also check that the enrollment is theirs. */
@Configuration
public class SegurancaDoAprendizado {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http)
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers("/api/v1/matriculas", "/api/v1/matriculas/**", "/api/v1/progresso")
                        .hasRole(Perfis.ALUNO)
                        .anyRequest().denyAll())
                .build();
    }
}
