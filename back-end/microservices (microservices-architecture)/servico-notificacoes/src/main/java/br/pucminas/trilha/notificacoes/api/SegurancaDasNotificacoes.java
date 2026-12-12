package br.pucminas.trilha.notificacoes.api;

import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Notificações has no API: only the health and metrics of the chassis answer. */
@Configuration
public class SegurancaDasNotificacoes {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, SegurancaPadrao padrao) throws Exception {
        return padrao.aplicar(http).authorizeHttpRequests(regras -> regras.anyRequest().denyAll()).build();
    }
}
