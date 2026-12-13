package br.pucminas.plantao.seguranca;

import br.pucminas.plantao.PlantaoProperties;
import br.pucminas.plantao.modelo.repositorios.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * The sample users are created without a password. On start, those who still have none receive SENHA_INICIAL,
 * hashed with BCrypt; changing the variable later does not change passwords already stored.
 */
@Component
class SenhaInicialDosUsuarios {

    private static final Logger LOG = LoggerFactory.getLogger(SenhaInicialDosUsuarios.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final PlantaoProperties propriedades;

    SenhaInicialDosUsuarios(UsuarioRepository usuarios, PasswordEncoder codificador,
                            PlantaoProperties propriedades) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.propriedades = propriedades;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void definirSenhasPendentes() {
        if (!StringUtils.hasText(propriedades.senhaInicial())) {
            LOG.warn("SENHA_INICIAL vazia: os usuários sem senha não conseguem entrar");
            return;
        }
        String hash = codificador.encode(propriedades.senhaInicial());
        usuarios.findBySenhaHashIsNull().forEach(usuario -> usuario.definirSenhaHash(hash));
    }
}
