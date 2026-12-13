package br.pucminas.navalha.web.painel;

import br.pucminas.navalha.modelo.servicos.CalculadoraComissao;
import br.pucminas.navalha.web.seguranca.UsuarioNavalha;
import br.pucminas.navalha.web.tela.ComissoesDTO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;

/** RF13: the commissions of the month, for the manager only. */
@Controller
class RelatorioController {

    private final CalculadoraComissao comissoes;

    RelatorioController(CalculadoraComissao comissoes) {
        this.comissoes = comissoes;
    }

    @GetMapping("/painel/comissoes")
    String comissoes(@RequestParam(required = false) YearMonth mes, @AuthenticationPrincipal UsuarioNavalha usuario,
                     Model tela) {
        tela.addAttribute("relatorio", ComissoesDTO.de(comissoes.doMes(usuario.operador(), mes)));
        return "painel/comissoes";
    }
}
