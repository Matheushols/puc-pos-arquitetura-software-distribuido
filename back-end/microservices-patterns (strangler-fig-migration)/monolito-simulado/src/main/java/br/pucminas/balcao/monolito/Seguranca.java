package br.pucminas.balcao.monolito;

import com.nimbusds.jose.JOSEException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/** Only the old orders of the app need a login. The till and the integration are closed at the gateway. */
@Configuration
class Seguranca {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras.requestMatchers("/api/app/**").authenticated()
                        .anyRequest().permitAll())
                .oauth2ResourceServer(servidor -> servidor.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    JwtDecoder decodificador(Tokens tokens) throws JOSEException {
        return NimbusJwtDecoder.withPublicKey(tokens.chave().toRSAPublicKey()).build();
    }
}
