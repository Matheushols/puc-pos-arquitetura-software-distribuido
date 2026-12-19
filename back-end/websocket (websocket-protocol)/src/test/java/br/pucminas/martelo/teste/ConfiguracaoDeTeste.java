package br.pucminas.martelo.teste;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@TestConfiguration
class ConfiguracaoDeTeste {

    @Bean
    @Primary
    Clock relogioDeTeste() {
        return RelogioDeTeste.UNICO;
    }

    /** In place of Keycloak: the token is "user id~role~name". */
    @Bean
    JwtDecoder tokenDeTeste() {
        return token -> {
            String[] partes = token.split("~");
            return Jwt.withTokenValue(token).header("alg", "none").subject(partes[0])
                    .claim("realm_access", Map.of("roles", List.of(partes[1])))
                    .claim("name", partes[2]).claim("preferred_username", partes[2].toLowerCase())
                    .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();
        };
    }
}
