package br.pucminas.navalha.modelo.servicos;

import br.pucminas.navalha.modelo.dados.CredencialPainel;
import br.pucminas.navalha.modelo.entidades.UsuarioPainel;
import br.pucminas.navalha.modelo.repositorios.UsuarioPainelRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/** The panel users, as the sign-in needs them. Password hashing is done by the caller, outside the model. */
@Service
public class ServicoUsuarios {

    private final UsuarioPainelRepository usuarios;

    public ServicoUsuarios(UsuarioPainelRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public Optional<CredencialPainel> credencial(String email) {
        return usuarios.findByEmailIgnoreCase(email.strip())
                .filter(u -> u.getSenhaHash() != null)
                .map(u -> new CredencialPainel(u.getEmail(), u.getSenhaHash(), u.getSalaoId(), u.getProfissionalId(),
                        u.getPerfil()));
    }

    /** The sample users of V3 start without a password; this gives all of them the same initial one. */
    @Transactional
    public int definirSenhaInicial(String senhaHash) {
        List<UsuarioPainel> semSenha = usuarios.findBySenhaHashIsNull();
        semSenha.forEach(u -> u.definirSenhaHash(senhaHash));
        return semSenha.size();
    }
}
