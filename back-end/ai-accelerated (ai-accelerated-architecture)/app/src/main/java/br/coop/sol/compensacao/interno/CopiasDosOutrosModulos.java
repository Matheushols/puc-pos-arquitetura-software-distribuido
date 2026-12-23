package br.coop.sol.compensacao.interno;

import br.coop.sol.geracao.FechamentoMensalDaUsina;
import br.coop.sol.geracao.Usinas;
import br.coop.sol.rateio.ListaDeRateioEnviada;
import br.coop.sol.rateio.ListasDeRateio;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** ADR-SOL-01: this module never reads the tables of the others. It keeps what it needs from their events. */
@Component
class CopiasDosOutrosModulos {

    private final ListasDeRateio listas;
    private final Usinas usinas;
    private final RepositorioDeCompensacao repositorio;

    CopiasDosOutrosModulos(ListasDeRateio listas, Usinas usinas, RepositorioDeCompensacao repositorio) {
        this.listas = listas;
        this.usinas = usinas;
        this.repositorio = repositorio;
    }

    @ApplicationModuleListener
    void aoEnviarLista(ListaDeRateioEnviada evento) {
        repositorio.copiarLista(listas.enviada(evento.usinaId(), evento.ciclo()),
                usinas.porId(evento.usinaId()).conexao());
    }

    @ApplicationModuleListener
    void aoFecharGeracao(FechamentoMensalDaUsina evento) {
        repositorio.copiarGeracao(evento);
    }
}
