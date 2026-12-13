package br.pucminas.navalha.web.seguranca;

import br.pucminas.navalha.NavalhaProperties;
import br.pucminas.navalha.modelo.servicos.ServicoUsuarios;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The sample users of V3 have no password in the repository (series standards: no secrets in Git). On startup,
 * they get PAINEL_SENHA from the environment, hashed with BCrypt.
 */
@Component
class SenhaInicialDoPainel implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(SenhaInicialDoPainel.class);

    private final ServicoUsuarios usuarios;
    private final PasswordEncoder codificador;
    private final String senha;

    SenhaInicialDoPainel(ServicoUsuarios usuarios, PasswordEncoder codificador, NavalhaProperties propriedades) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.senha = propriedades.painel().senhaExemplo();
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (!StringUtils.hasText(senha)) {
            return;
        }
        int definidos = usuarios.definirSenhaInicial(codificador.encode(senha));
        if (definidos > 0) {
            LOG.info("Senha inicial definida para {} usuário(s) do painel", definidos);
        }
    }
}
