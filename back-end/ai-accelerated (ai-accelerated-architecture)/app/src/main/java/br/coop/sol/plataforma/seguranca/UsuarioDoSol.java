package br.coop.sol.plataforma.seguranca;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Who is calling: the operator, the inverters of the plants, or a subscriber with their own units. */
public class UsuarioDoSol extends User {

    private final UUID assinanteId;
    private final Set<String> unidades;

    private UsuarioDoSol(String login, String senhaHash, Papel papel, UUID assinanteId, Set<String> unidades) {
        super(login, senhaHash, List.of(new SimpleGrantedAuthority("ROLE_" + papel)));
        this.assinanteId = assinanteId;
        this.unidades = unidades;
    }

    static UsuarioDoSol daCooperativa(String login, String senhaHash, Papel papel) {
        return new UsuarioDoSol(login, senhaHash, papel, null, Set.of());
    }

    static UsuarioDoSol assinante(String login, CredenciaisDeAssinantes.Credencial credencial) {
        return new UsuarioDoSol(login, credencial.senhaHash(), Papel.ASSINANTE, credencial.assinanteId(),
                credencial.unidades());
    }

    public boolean podeVerUnidade(String numeroUc) {
        return operador() || unidades.contains(numeroUc);
    }

    public boolean podeVerAssinante(UUID id) {
        return operador() || id.equals(assinanteId);
    }

    private boolean operador() {
        return getAuthorities().contains(new SimpleGrantedAuthority("ROLE_" + Papel.OPERADOR));
    }

    enum Papel { OPERADOR, USINA, ASSINANTE }
}
