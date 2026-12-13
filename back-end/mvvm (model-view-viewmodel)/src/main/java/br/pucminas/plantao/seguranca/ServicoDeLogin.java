package br.pucminas.plantao.seguranca;

import br.pucminas.plantao.modelo.entidades.Usuario;
import br.pucminas.plantao.modelo.repositorios.UsuarioRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/** Signs in the users of the USUARIO table. A user without a password yet cannot sign in. */
@Service
class ServicoDeLogin implements UserDetailsService {

    private final UsuarioRepository usuarios;

    ServicoDeLogin(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public UserDetails loadUserByUsername(String login) {
        Usuario usuario = usuarios.findByLogin(login.trim().toLowerCase())
                .filter(Usuario::temSenha)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário ou senha inválidos"));
        return User.withUsername(usuario.getLogin())
                .password(usuario.getSenhaHash())
                .authorities(List.of(new SimpleGrantedAuthority(usuario.getPerfil().autoridade())))
                .build();
    }
}
