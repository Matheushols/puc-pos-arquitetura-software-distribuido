package br.pucminas.plantao.seguranca;

import br.pucminas.plantao.modelo.dados.Operador;
import br.pucminas.plantao.modelo.repositorios.UsuarioRepository;
import br.pucminas.plantao.modelo.servicos.UsuarioAtual;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** The signed-in user of the request, or the system when the action comes from the clock. */
@Component
class UsuarioAtualDaSessao implements UsuarioAtual {

    private final UsuarioRepository usuarios;

    UsuarioAtualDaSessao(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Operador atual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null || autenticacao instanceof AnonymousAuthenticationToken) {
            return Operador.SISTEMA;
        }
        return usuarios.findByLogin(autenticacao.getName())
                .map(usuario -> new Operador(usuario.getId(), usuario.getNome(), usuario.getPerfil()))
                .orElseGet(() -> new Operador(null, autenticacao.getName(), null));
    }
}
