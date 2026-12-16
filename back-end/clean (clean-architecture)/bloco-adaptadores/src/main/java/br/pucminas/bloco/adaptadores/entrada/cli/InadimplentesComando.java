package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.adaptadores.entrada.AutenticadorDeToken;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoInadimplencia;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.CondominioId;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "inadimplentes", exitCodeOnInvalidInput = ApresentadorTexto.ERRO,
        description = "Lista as unidades com cota vencida.")
public class InadimplentesComando extends ComandoDoSindico {

    @Option(names = "--condominio", required = true, converter = Conversores.DeCondominio.class)
    CondominioId condominio;

    @Option(names = "--formato", defaultValue = "tabela", converter = Conversores.DeFormato.class,
            description = "tabela ou csv (padrão: ${DEFAULT-VALUE})")
    ApresentadorInadimplenciaTexto.Formato formato;

    private final ConsultarInadimplencia consultarInadimplencia;

    public InadimplentesComando(ConsultarInadimplencia consultarInadimplencia, AutenticadorDeToken autenticador) {
        super(autenticador);
        this.consultarInadimplencia = consultarInadimplencia;
    }

    @Override
    protected int executar(Solicitante solicitante) {
        var apresentador = new ApresentadorInadimplenciaTexto(saida(), erros(), formato);
        consultarInadimplencia.executar(new PedidoInadimplencia(solicitante, condominio), apresentador);
        return apresentador.codigoDeSaida();
    }
}
