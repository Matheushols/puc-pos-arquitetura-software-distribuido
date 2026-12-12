package br.pucminas.navalha.web.seguranca;

import br.pucminas.navalha.modelo.servicos.ServicoUsuarios;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/** Loads the panel user through the model; the web layer never touches a repository (section 13, rule 2). */
@Component
class ServicoDeLogin implements UserDetailsService {

    private final ServicoUsuarios usuarios;
    private final TentativasDeLogin tentativas;

    ServicoDeLogin(ServicoUsuarios usuarios, TentativasDeLogin tentativas) {
        this.usuarios = usuarios;
        this.tentativas = tentativas;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return usuarios.credencial(email)
                .map(c -> new UsuarioNavalha(c, !tentativas.bloqueado(email)))
                .orElseThrow(() -> new UsernameNotFoundException("Usuário ou senha inválidos"));
    }
}
