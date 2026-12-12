package br.pucminas.navalha.web.publico;

import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import br.pucminas.navalha.web.tela.CancelamentoDTO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** RF09: the link of the e-mail shows the booking, warns about the cost and cancels (RN07, RN08). */
@Controller
@RequestMapping("/cancelar/{token}")
class CancelamentoController {

    private final ServicoAgenda agenda;

    CancelamentoController(ServicoAgenda agenda) {
        this.agenda = agenda;
    }

    @GetMapping
    String mostrar(@PathVariable String token, Model tela) {
        tela.addAttribute("cancelamento", CancelamentoDTO.de(agenda.resumoCancelamento(token)));
        return "publico/cancelar";
    }

    @PostMapping
    String cancelar(@PathVariable String token, RedirectAttributes redirecionamento) {
        try {
            agenda.cancelar(token);
        } catch (RegraNegocioException e) {
            redirecionamento.addFlashAttribute("aviso", e.getMessage());
        }
        return "redirect:/cancelar/{token}/resultado";
    }

    @GetMapping("/resultado")
    String resultado(@PathVariable String token, Model tela) {
        tela.addAttribute("cancelamento", CancelamentoDTO.de(agenda.resumoCancelamento(token)));
        return "publico/cancelado";
    }
}
