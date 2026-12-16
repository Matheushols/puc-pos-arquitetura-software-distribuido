package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.contas.GerarPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.contas.PedidoPrestacaoDeContas;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "prestacao-contas", exitCodeOnInvalidInput = ApresentadorTexto.ERRO,
        description = "Mostra a prestação de contas da competência.")
public class PrestacaoContasComando extends ComandoDoSindico {

    @Option(names = "--condominio", required = true, converter = Conversores.DeCondominio.class)
    CondominioId condominio;

    @Option(names = "--competencia", required = true, paramLabel = "<aaaa-mm>",
            converter = Conversores.DeCompetencia.class)
    Competencia competencia;

    private final GerarPrestacaoDeContas gerarPrestacaoDeContas;

    public PrestacaoContasComando(GerarPrestacaoDeContas gerarPrestacaoDeContas, AutenticadorDeToken autenticador) {
        super(autenticador);
        this.gerarPrestacaoDeContas = gerarPrestacaoDeContas;
    }

    @Override
    protected int executar(Solicitante solicitante) {
        var apresentador = new ApresentadorPrestacaoDeContasTexto(saida(), erros());
        gerarPrestacaoDeContas.executar(new PedidoPrestacaoDeContas(solicitante, condominio, competencia),
                apresentador);
        return apresentador.codigoDeSaida();
    }
}
