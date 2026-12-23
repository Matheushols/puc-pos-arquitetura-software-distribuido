package br.coop.sol.adesao.interno;

import br.coop.sol.adesao.Adesoes;
import br.coop.sol.rateio.Cota;
import br.coop.sol.rateio.ListaDeRateioEnviada;
import br.coop.sol.rateio.ListasDeRateio;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ReacoesDaAdesao {

    private final ListasDeRateio listas;
    private final RepositorioDeAssinantes repositorio;
    private final Adesoes adesoes;

    ReacoesDaAdesao(ListasDeRateio listas, RepositorioDeAssinantes repositorio, Adesoes adesoes) {
        this.listas = listas;
        this.repositorio = repositorio;
        this.adesoes = adesoes;
    }

    @ApplicationModuleListener
    void aoEnviarLista(ListaDeRateioEnviada evento) {
        repositorio.confirmarNaLista(listas.enviada(evento.usinaId(), evento.ciclo()).cotas().stream()
                .map(Cota::numeroUc).toList());
        adesoes.virarCiclo();
    }

    @Component
    @ConditionalOnProperty("sol.tarefas.ativas")
    static class ViradaDeCiclo {

        private final Adesoes adesoes;

        ViradaDeCiclo(Adesoes adesoes) {
            this.adesoes = adesoes;
        }

        @Scheduled(cron = "0 5 0 * * *", zone = "${sol.fuso}")
        void virarCiclo() {
            adesoes.virarCiclo();
        }
    }
}
