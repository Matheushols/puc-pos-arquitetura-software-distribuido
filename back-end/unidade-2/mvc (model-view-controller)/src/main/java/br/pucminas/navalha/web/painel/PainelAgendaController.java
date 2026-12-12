package br.pucminas.navalha.web.painel;

import br.pucminas.navalha.modelo.dados.LinhaAgenda;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import br.pucminas.navalha.web.Htmx;
import br.pucminas.navalha.web.form.EncaixeForm;
import br.pucminas.navalha.web.seguranca.UsuarioNavalha;
import br.pucminas.navalha.web.tela.AgendaDoDiaDTO;
import br.pucminas.navalha.web.tela.LinhaAgendaDTO;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/** RF10 to RF12: the day's agenda, finished and no-show marks, and fit-ins. */
@Controller
@RequestMapping("/painel")
class PainelAgendaController {

    private final ServicoAgenda agenda;

    PainelAgendaController(ServicoAgenda agenda) {
        this.agenda = agenda;
    }

    @GetMapping("/agenda")
    String agenda(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                  @AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("agenda", AgendaDoDiaDTO.de(agenda.agendaDoDia(usuario.operador(), dia)));
        if (!tela.containsAttribute("encaixe")) {
            tela.addAttribute("encaixe", new EncaixeForm());
        }
        return "painel/agenda-dia";
    }

    @PostMapping("/agendamentos/{id}/concluir")
    String concluir(@PathVariable long id, @RequestParam(required = false) String dia,
                    @RequestHeader(value = Htmx.CABECALHO, required = false) String htmx,
                    @AuthenticationPrincipal UsuarioNavalha usuario, Model tela, RedirectAttributes redirecionamento) {
        return linha(agenda.marcarConcluido(usuario.operador(), id), htmx, dia, tela, redirecionamento);
    }

    /** Section 16.5: HTMX swaps only this booking's card, which turns grey with the FALTA status. */
    @PostMapping("/agendamentos/{id}/falta")
    String falta(@PathVariable long id, @RequestParam(required = false) String dia,
                 @RequestHeader(value = Htmx.CABECALHO, required = false) String htmx,
                 @AuthenticationPrincipal UsuarioNavalha usuario, Model tela, RedirectAttributes redirecionamento) {
        return linha(agenda.marcarFalta(usuario.operador(), id), htmx, dia, tela, redirecionamento);
    }

    @PostMapping("/encaixes")
    String encaixar(@Valid @ModelAttribute("encaixe") EncaixeForm encaixe, BindingResult erros,
                    @AuthenticationPrincipal UsuarioNavalha usuario, RedirectAttributes redirecionamento) {
        redirecionamento.addAttribute("dia", String.valueOf(encaixe.getDia()));
        if (erros.hasErrors()) {
            devolverFormulario(encaixe, erros, "Confira os campos do encaixe.", redirecionamento);
            return "redirect:/painel/agenda";
        }
        try {
            agenda.encaixar(usuario.operador(), encaixe.paraPedido());
            redirecionamento.addFlashAttribute("sucesso", "Encaixe marcado.");
        } catch (RegraNegocioException e) {
            devolverFormulario(encaixe, erros, e.getMessage(), redirecionamento);
        }
        return "redirect:/painel/agenda";
    }

    /** Without JavaScript the form posts normally, and the whole agenda comes back (section 6.2). */
    private static String linha(LinhaAgenda linha, String htmx, String dia, Model tela,
                                RedirectAttributes redirecionamento) {
        if (!Htmx.requisicao(htmx)) {
            redirecionamento.addAttribute("dia", dia);
            return "redirect:/painel/agenda";
        }
        tela.addAttribute("linha", LinhaAgendaDTO.de(linha));
        tela.addAttribute("dia", dia);
        return "painel/agenda-dia :: linha";
    }

    private static void devolverFormulario(EncaixeForm encaixe, BindingResult erros, String mensagem,
                                           RedirectAttributes redirecionamento) {
        redirecionamento.addFlashAttribute("encaixe", encaixe);
        redirecionamento.addFlashAttribute(BindingResult.MODEL_KEY_PREFIX + "encaixe", erros);
        redirecionamento.addFlashAttribute("erroEncaixe", mensagem);
    }
}
