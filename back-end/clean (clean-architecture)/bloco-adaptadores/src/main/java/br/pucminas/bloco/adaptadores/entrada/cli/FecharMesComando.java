package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** Section 9.2: {@code bloco fechar-mes --condominio ipe --competencia 2026-12}. */
@Command(name = "fechar-mes", exitCodeOnInvalidInput = ApresentadorTexto.ERRO,
        description = "Fecha a competência e faz o rateio.")
public class FecharMesComando extends ComandoDoSindico {

    @Option(names = "--condominio", required = true, converter = Conversores.DeCondominio.class)
    CondominioId condominio;

    @Option(names = "--competencia", required = true, paramLabel = "<aaaa-mm>",
            converter = Conversores.DeCompetencia.class)
    Competencia competencia;

    private final FecharMesERatear fecharMesERatear;

    public FecharMesComando(FecharMesERatear fecharMesERatear, AutenticadorDeToken autenticador) {
        super(autenticador);
        this.fecharMesERatear = fecharMesERatear;
    }

    @Override
    protected int executar(Solicitante solicitante) {
        var apresentador = new ApresentadorFechamentoTexto(saida(), erros());
        fecharMesERatear.executar(new PedidoFechamento(solicitante, condominio, competencia), apresentador);
        return apresentador.codigoDeSaida();
    }
}
