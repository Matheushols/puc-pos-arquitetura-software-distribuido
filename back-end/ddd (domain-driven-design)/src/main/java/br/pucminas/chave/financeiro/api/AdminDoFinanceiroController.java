package br.pucminas.chave.financeiro.api;

import br.pucminas.chave.financeiro.aplicacao.Faturamento;
import br.pucminas.chave.financeiro.aplicacao.RepasseAoProprietario;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Section 22.7: runs the jobs of Financeiro on demand (role OPERACAO). */
@RestController
@RequestMapping("/admin/financeiro")
class AdminDoFinanceiroController {

    private final Faturamento faturamento;
    private final RepasseAoProprietario repasses;

    AdminDoFinanceiroController(Faturamento faturamento, RepasseAoProprietario repasses) {
        this.faturamento = faturamento;
        this.repasses = repasses;
    }

    @PostMapping("/cobrancas")
    Faturamento.Resultado gerarCobrancas() {
        return faturamento.executarDoDia();
    }

    @PostMapping("/repasses")
    Map<String, Integer> realizarRepasses() {
        return Map.of("realizados", repasses.realizarDoDia());
    }
}
