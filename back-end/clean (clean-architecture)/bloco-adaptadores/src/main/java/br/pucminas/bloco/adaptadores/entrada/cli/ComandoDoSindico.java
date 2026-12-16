package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

import java.io.PrintWriter;
import java.util.Optional;
import java.util.concurrent.Callable;

/**
 * Section 17: anyone at the front desk computer could run a command, so each one requires the síndico's token,
 * read from {@code BLOCO_TOKEN_SINDICO}, and logs who ran it. The use case still checks the permission.
 */
public abstract class ComandoDoSindico implements Callable<Integer> {

    public static final String VARIAVEL_DO_TOKEN = "BLOCO_TOKEN_SINDICO";

    private static final Logger LOG = LoggerFactory.getLogger(ComandoDoSindico.class);

    @Spec
    CommandSpec spec;

    /** Hidden: the token comes from the environment; the option exists so tests can provide it. */
    @Option(names = "--token", hidden = true, defaultValue = "${env:" + VARIAVEL_DO_TOKEN + "}")
    String token;

    private final AutenticadorDeToken autenticador;

    protected ComandoDoSindico(AutenticadorDeToken autenticador) {
        this.autenticador = autenticador;
    }

    @Override
    public Integer call() {
        Optional<Solicitante> solicitante = token == null || token.isBlank() ? Optional.empty()
                : autenticador.autenticar(token);
        if (solicitante.isEmpty()) {
            erros().println("Token ausente ou inválido: defina " + VARIAVEL_DO_TOKEN + " com o token do síndico");
            erros().flush();
            return ApresentadorTexto.ERRO;
        }
        LOG.info("comando {} executado por {} ({})", spec.qualifiedName(" "), solicitante.get().login(),
                solicitante.get().papel());
        return executar(solicitante.get());
    }

    protected abstract int executar(Solicitante solicitante);

    protected PrintWriter saida() {
        return spec.commandLine().getOut();
    }

    protected PrintWriter erros() {
        return spec.commandLine().getErr();
    }
}
