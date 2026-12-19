package br.pucminas.martelo.seguranca;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.oauth2.jwt.Jwt;

/** What the application reads from the Keycloak token. */
public final class UsuarioDoToken {

    private UsuarioDoToken() {
    }

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    public static String nome(Jwt jwt) {
        String nome = jwt.getClaimAsString("name");
        return nome == null || nome.isBlank() ? login(jwt) : nome;
    }

    public static String login(Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return login == null ? jwt.getSubject() : login;
    }

    public static Identidade identidade(Jwt jwt) {
        return new Identidade(id(jwt), papeis(jwt), jwt.getExpiresAt());
    }

    static Set<String> papeis(Jwt jwt) {
        return ConfiguracaoSeguranca.papeisDoRealm(jwt.getClaimAsMap("realm_access")).stream()
                .map(String::valueOf).collect(Collectors.toUnmodifiableSet());
    }
}
