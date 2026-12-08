package br.pucminas.volta.compras.config;

import br.pucminas.volta.compras.aplicacao.CadastroDeLojas;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the stores of section 16 if they are missing. Their secrets come from the environment. */
@Component
class LojasDeExemplo implements ApplicationRunner {

    private final CadastroDeLojas cadastro;
    private final ComprasProperties propriedades;

    LojasDeExemplo(CadastroDeLojas cadastro, ComprasProperties propriedades) {
        this.cadastro = cadastro;
        this.propriedades = propriedades;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        propriedades.lojasExemplo().forEach(cadastro::garantir);
    }
}
