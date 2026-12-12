package br.pucminas.trilha.plataforma.seguranca;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who is calling, read from the validated token. Services keep only {@code id} (the Keycloak {@code sub}); the name is
 * used on the spot and only Certificados stores it (section 19.2, LGPD).
 */
public record Usuario(String id, String nome, Set<String> perfis) {

    public static Usuario de(Jwt token) {
        String nome = token.getClaimAsString("name");
        return new Usuario(token.getSubject(), nome != null ? nome : token.getClaimAsString("preferred_username"),
                perfisDe(token));
    }

    public boolean tem(String perfil) {
        return perfis.contains(perfil);
    }

    public boolean admin() {
        return tem(Perfis.ADMIN);
    }

    static Set<String> perfisDe(Jwt token) {
        Map<String, Object> acesso = token.getClaimAsMap("realm_access");
        if (acesso == null || !(acesso.get("roles") instanceof Collection<?> perfis)) {
            return Set.of();
        }
        List<String> nomes = perfis.stream().map(String::valueOf).toList();
        return Set.copyOf(nomes);
    }
}
