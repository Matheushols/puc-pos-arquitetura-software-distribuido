package br.pucminas.chave.plataforma.seguranca;

import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.plataforma.PropriedadesDaPlataforma;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Identity is a generic subdomain (section 7.1): the sample people come from configuration and share the
 * password in {@code SENHA_INICIAL}, kept only as a BCrypt hash.
 */
@Component
public class DiretorioDeUsuarios implements UserDetailsService {

    private final Map<String, UsuarioDaChave> porLogin;
    private final Map<PessoaId, UsuarioDaChave> porPessoa;

    DiretorioDeUsuarios(PropriedadesDaPlataforma propriedades, PasswordEncoder codificador) {
        String senha = propriedades.senhaInicial();
        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException("SENHA_INICIAL não foi informada (senha dos usuários de exemplo)");
        }
        String senhaCodificada = codificador.encode(senha);
        this.porLogin = propriedades.usuarios().stream()
                .map(u -> new UsuarioDaChave(u.login(), senhaCodificada, new PessoaId(u.pessoaId()), u.nome(),
                        u.email(), u.papeis()))
                .collect(Collectors.toUnmodifiableMap(UsuarioDaChave::getUsername, Function.identity()));
        this.porPessoa = porLogin.values().stream()
                .collect(Collectors.toUnmodifiableMap(UsuarioDaChave::pessoaId, Function.identity()));
    }

    @Override
    public UsuarioDaChave loadUserByUsername(String login) {
        UsuarioDaChave usuario = porLogin.get(login);
        if (usuario == null) throw new UsernameNotFoundException(login);
        // Spring Security erases the password of the instance it authenticates, so it gets a copy.
        return new UsuarioDaChave(usuario.getUsername(), usuario.getPassword(), usuario.pessoaId(), usuario.nome(),
                usuario.email(), usuario.getAuthorities().stream()
                .map(a -> a.getAuthority().substring("ROLE_".length()))
                .filter(papel -> !papel.equals("PESSOA")).toList());
    }

    public Optional<UsuarioDaChave> porPessoa(PessoaId pessoaId) {
        return Optional.ofNullable(porPessoa.get(pessoaId));
    }
}
