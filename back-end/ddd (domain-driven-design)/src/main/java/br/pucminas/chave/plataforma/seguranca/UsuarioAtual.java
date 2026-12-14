package br.pucminas.chave.plataforma.seguranca;

import br.pucminas.chave.comum.PessoaId;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Who is calling. The api layer reads it and hands the {@link PessoaId} to the application services. */
@Component
public class UsuarioAtual {

    public PessoaId pessoaId() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioDaChave usuario) {
            return usuario.pessoaId();
        }
        throw new IllegalStateException("Nenhuma pessoa autenticada");
    }

    public boolean temPapel(String papel) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + papel));
    }
}
