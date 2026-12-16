package br.pucminas.bloco.aplicacao.cli;

import br.pucminas.bloco.adaptadores.entrada.cli.BlocoCli;
import br.pucminas.bloco.adaptadores.entrada.cli.ComandoDoSindico;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;
import picocli.CommandLine;

/**
 * Runs the command given on the command line. The commands are created by Spring, so they get the same use case
 * beans the API uses; the exit code of the command becomes the exit code of the process.
 */
@Component
class ExecucaoDaLinhaDeComando implements CommandLineRunner, ExitCodeGenerator {

    private final AutowireCapableBeanFactory fabrica;
    private int codigoDeSaida;

    ExecucaoDaLinhaDeComando(AutowireCapableBeanFactory fabrica) {
        this.fabrica = fabrica;
    }

    @Override
    public void run(String... argumentos) {
        codigoDeSaida = new CommandLine(BlocoCli.class, new CommandLine.IFactory() {
            @Override
            public <K> K create(Class<K> tipo) throws Exception {
                return ComandoDoSindico.class.isAssignableFrom(tipo) ? fabrica.createBean(tipo)
                        : CommandLine.defaultFactory().create(tipo);
            }
        }).execute(argumentos);
    }

    @Override
    public int getExitCode() {
        return codigoDeSaida;
    }
}
