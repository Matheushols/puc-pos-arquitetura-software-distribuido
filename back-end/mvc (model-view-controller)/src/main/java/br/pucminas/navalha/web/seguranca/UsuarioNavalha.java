package br.pucminas.navalha.web.seguranca;

import br.pucminas.navalha.modelo.dados.CredencialPainel;
import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.valores.Perfil;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** The signed-in panel user. It carries the salon, so every panel action is filtered by it (section 18). */
public class UsuarioNavalha implements UserDetails {

    private final String email;
    private final String senhaHash;
    private final long salaoId;
    private final Long profissionalId;
    private final Perfil perfil;
    private final boolean desbloqueado;

    public UsuarioNavalha(CredencialPainel credencial, boolean desbloqueado) {
        this.email = credencial.email();
        this.senhaHash = credencial.senhaHash();
        this.salaoId = credencial.salaoId();
        this.profissionalId = credencial.profissionalId();
        this.perfil = credencial.perfil();
        this.desbloqueado = desbloqueado;
    }

    public Operador operador() {
        return new Operador(salaoId, profissionalId, perfil);
    }

    public boolean gerente() {
        return perfil == Perfil.GERENTE;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + perfil.name()));
    }

    @Override
    public String getPassword() {
        return senhaHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return desbloqueado;
    }
}
