package br.pucminas.trilha.plataforma.seguranca;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;

/** Keycloak puts the realm roles in {@code realm_access.roles}; Spring reads them as ROLE_aluno, ROLE_admin... */
public class PerfisDoKeycloak implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt token) {
        return Usuario.perfisDe(token).stream()
                .map(perfil -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + perfil))
                .toList();
    }
}
