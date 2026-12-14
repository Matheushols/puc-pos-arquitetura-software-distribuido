package br.pucminas.chave.locacao.api;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.linguagem.locacao.AluguelReajustado;
import br.pucminas.chave.locacao.aplicacao.Pendencias;
import br.pucminas.chave.locacao.aplicacao.Reajustes;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Section 22.7: runs the jobs of Locação on demand (role OPERACAO, see the security configuration). */
@RestController
@RequestMapping("/admin/locacao")
class AdminDaLocacaoController {

    private final Reajustes reajustes;
    private final Pendencias pendencias;

    AdminDaLocacaoController(Reajustes reajustes, Pendencias pendencias) {
        this.reajustes = reajustes;
        this.pendencias = pendencias;
    }

    @PostMapping("/reajustes")
    List<AluguelReajustado> aplicarReajustesDoDia() {
        return reajustes.aplicarDoDia();
    }

    @PostMapping("/contratos/{id}/reajuste")
    AluguelReajustado reajustarHoje(@PathVariable UUID id) {
        return reajustes.reajustarHoje(new ContratoId(id));
    }

    @PostMapping("/pendencias")
    Pendencias.Resultado executarPendencias() {
        return pendencias.executar();
    }
}
