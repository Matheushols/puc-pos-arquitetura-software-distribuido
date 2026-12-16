package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;

/** Runs the commands as the terminal would, on the in-memory use cases, and keeps what they print. */
final class Terminal {

    static final String TOKEN = "token-do-sindico-de-teste";

    final StringWriter saida = new StringWriter();
    final StringWriter erros = new StringWriter();
    private final CommandLine linhaDeComando;

    Terminal(Cenario cenario) {
        AutenticadorDeToken autenticador = token -> TOKEN.equals(token) ? Optional.of(Cenario.SINDICO)
                : Optional.empty();
        linhaDeComando = new CommandLine(BlocoCli.class, new CommandLine.IFactory() {
            @Override
            public <K> K create(Class<K> tipo) throws Exception {
                Object comando = switch (tipo.getSimpleName()) {
                    case "FecharMesComando" -> new FecharMesComando(cenario.fecharMesERatear(), autenticador);
                    case "EmitirCobrancasComando" -> new EmitirCobrancasComando(cenario.emitirCobrancas(),
                            autenticador);
                    case "InadimplentesComando" -> new InadimplentesComando(cenario.consultarInadimplencia(),
                            autenticador);
                    case "PrestacaoContasComando" -> new PrestacaoContasComando(cenario.gerarPrestacaoDeContas(),
                            autenticador);
                    default -> CommandLine.defaultFactory().create(tipo);
                };
                return tipo.cast(comando);
            }
        });
        linhaDeComando.setOut(new PrintWriter(saida, true));
        linhaDeComando.setErr(new PrintWriter(erros, true));
    }

    int executar(String... argumentos) {
        saida.getBuffer().setLength(0);
        erros.getBuffer().setLength(0);
        return linhaDeComando.execute(argumentos);
    }

    int comToken(String... argumentos) {
        String[] comToken = new String[argumentos.length + 2];
        System.arraycopy(argumentos, 0, comToken, 0, argumentos.length);
        comToken[argumentos.length] = "--token";
        comToken[argumentos.length + 1] = TOKEN;
        return executar(comToken);
    }
}
