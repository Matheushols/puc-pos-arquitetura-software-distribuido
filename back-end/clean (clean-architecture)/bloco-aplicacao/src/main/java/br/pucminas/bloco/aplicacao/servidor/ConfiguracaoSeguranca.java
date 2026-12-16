package br.pucminas.bloco.aplicacao.servidor;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import java.net.URI;

/**
 * Section 17: a stateless API with bearer tokens, so there is no session cookie for CSRF to ride on. Who may do
 * what is decided by the use cases; here only "is anyone there". The provider's webhook is open at this level and
 * checked by its HMAC signature in the adapter.
 */
@Configuration
@EnableWebSecurity
class ConfiguracaoSeguranca {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, AutenticadorDeToken autenticador,
                                          ObjectMapper json) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new FiltroDeToken(autenticador), AnonymousAuthenticationFilter.class)
                .exceptionHandling(erros -> erros.authenticationEntryPoint(semToken(json)))
                .authorizeHttpRequests(pedidos -> pedidos
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/webhooks/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }

    private static AuthenticationEntryPoint semToken(ObjectMapper json) {
        return (pedido, resposta, excecao) -> {
            ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                    "Informe um token válido no cabeçalho Authorization: Bearer <token>");
            problema.setType(URI.create("https://bloco.exemplo/problemas/nao-autenticado"));
            problema.setTitle("nao-autenticado");
            resposta.setStatus(HttpStatus.UNAUTHORIZED.value());
            resposta.setHeader("WWW-Authenticate", "Bearer");
            resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            json.writeValue(resposta.getOutputStream(), problema);
        };
    }
}
