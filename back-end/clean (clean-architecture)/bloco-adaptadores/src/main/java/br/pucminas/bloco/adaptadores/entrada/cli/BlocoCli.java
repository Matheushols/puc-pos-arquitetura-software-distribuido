package br.pucminas.bloco.adaptadores.entrada.cli;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Spec;

/** Section 14.2: the síndico's terminal. Each command calls the same use case the API calls. */
@Command(name = "bloco", mixinStandardHelpOptions = true, exitCodeOnInvalidInput = ApresentadorTexto.ERRO,
        description = "Gestão financeira do condomínio pela linha de comando.",
        subcommands = {FecharMesComando.class, EmitirCobrancasComando.class, InadimplentesComando.class,
                PrestacaoContasComando.class})
public class BlocoCli implements Runnable {

    @Spec
    CommandSpec spec;

    @Override
    public void run() {
        throw new ParameterException(spec.commandLine(), "Informe um comando");
    }
}
