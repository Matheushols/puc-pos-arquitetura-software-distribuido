package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.cobranca.EmitirCobrancas;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoEmissao;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "emitir-cobrancas", exitCodeOnInvalidInput = ApresentadorTexto.ERRO,
        description = "Emite os boletos da competência fechada.")
public class EmitirCobrancasComando extends ComandoDoSindico {

    @Option(names = "--condominio", required = true, converter = Conversores.DeCondominio.class)
    CondominioId condominio;

    @Option(names = "--competencia", required = true, paramLabel = "<aaaa-mm>",
            converter = Conversores.DeCompetencia.class)
    Competencia competencia;

    private final EmitirCobrancas emitirCobrancas;

    public EmitirCobrancasComando(EmitirCobrancas emitirCobrancas, AutenticadorDeToken autenticador) {
        super(autenticador);
        this.emitirCobrancas = emitirCobrancas;
    }

    @Override
    protected int executar(Solicitante solicitante) {
        var apresentador = new ApresentadorEmissaoTexto(saida(), erros());
        emitirCobrancas.executar(new PedidoEmissao(solicitante, condominio, competencia), apresentador);
        return apresentador.codigoDeSaida();
    }
}
