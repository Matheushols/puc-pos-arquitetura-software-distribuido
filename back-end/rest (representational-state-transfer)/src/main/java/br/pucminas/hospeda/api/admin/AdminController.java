package br.pucminas.hospeda.api.admin;

import br.pucminas.hospeda.negocio.TarefasDiarias;
import br.pucminas.hospeda.webhooks.DespachanteWebhooks;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * The jobs on demand, for the operation of the Hospeda (consumer {@code operacao}). In the gateway, only this
 * consumer passes on {@code /admin/*}; the filter checks it again.
 */
@Hidden
@RestController
@RequestMapping("/admin/tarefas")
class AdminController {

    private final TarefasDiarias tarefas;
    private final DespachanteWebhooks despachante;

    AdminController(TarefasDiarias tarefas, DespachanteWebhooks despachante) {
        this.tarefas = tarefas;
        this.despachante = despachante;
    }

    @PostMapping("/no-show")
    Map<String, List<String>> noShow() {
        return Map.of("marcadas", tarefas.marcarNoShows());
    }

    @PostMapping("/webhooks")
    Map<String, Integer> webhooks() {
        return Map.of("tentadas", despachante.despacharPendentes());
    }

    @PostMapping("/lgpd")
    Map<String, Integer> lgpd() {
        return Map.of("reservasAnonimizadas", tarefas.apagarDadosPessoaisAntigos());
    }
}
