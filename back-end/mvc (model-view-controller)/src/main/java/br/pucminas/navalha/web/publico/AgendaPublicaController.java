package br.pucminas.navalha.web.publico;

import br.pucminas.navalha.NavalhaProperties;
import br.pucminas.navalha.modelo.dados.AgendamentoCriado;
import br.pucminas.navalha.modelo.dados.ResumoAgendamento;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import br.pucminas.navalha.web.Htmx;
import br.pucminas.navalha.web.form.ParametroProfissional;
import br.pucminas.navalha.web.form.PedidoAgendamentoForm;
import br.pucminas.navalha.web.tela.AgendamentoDTO;
import br.pucminas.navalha.web.tela.ListaHorariosDTO;
import br.pucminas.navalha.web.tela.PaginaSalaoDTO;
import br.pucminas.navalha.web.tela.ResumoConfirmacaoDTO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
import java.time.LocalDateTime;

/**
 * Section 10.2: every method reads the request, calls the model once and picks the view. No business rule here:
 * the {@code if}s only choose between a page, a fragment and a redirect.
 */
@Controller
@RequestMapping("/s/{slug}")
class AgendaPublicaController {

    private static final String QUALQUER = ParametroProfissional.QUALQUER;

    private final ServicoAgenda agenda;
    private final boolean pixSimulado;

    AgendaPublicaController(ServicoAgenda agenda, NavalhaProperties propriedades) {
        this.agenda = agenda;
        this.pixSimulado = propriedades.pix().simulado();
    }

    /** The salon page. With a service chosen (the form without JavaScript), it already brings the slot list. */
    @GetMapping
    String salao(@PathVariable String slug,
                 @RequestParam(required = false) Long servico,
                 @RequestParam(defaultValue = QUALQUER) String prof,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                 Model tela) {
        PaginaSalaoDTO pagina = PaginaSalaoDTO.de(agenda.paginaPublica(slug));
        tela.addAttribute("pagina", pagina);
        tela.addAttribute("escolha", new Escolha(servico == null ? "" : servico.toString(), prof,
                dia == null ? pagina.primeiroDia() : dia.toString()));
        if (servico != null && dia != null) {
            tela.addAttribute("horarios", lista(slug, servico, prof, dia));
        }
        return "publico/salao";
    }

    /** Section 9.3: HTMX gets only the fragment (T23); a plain request goes back to the full page. */
    @GetMapping("/horarios")
    String horarios(@PathVariable String slug,
                    @RequestParam long servico,
                    @RequestParam(defaultValue = QUALQUER) String prof,
                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                    @RequestHeader(value = Htmx.CABECALHO, required = false) String htmx,
                    Model tela, RedirectAttributes redirecionamento) {
        if (!Htmx.requisicao(htmx)) {
            redirecionamento.addAttribute("servico", servico);
            redirecionamento.addAttribute("prof", prof);
            redirecionamento.addAttribute("dia", dia.toString());
            return "redirect:/s/{slug}";
        }
        tela.addAttribute("horarios", lista(slug, servico, prof, dia));
        return "publico/horarios :: lista";
    }

    @GetMapping("/confirmar")
    String confirmar(@PathVariable String slug,
                     @RequestParam long servico,
                     @RequestParam(defaultValue = QUALQUER) String prof,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
                     Model tela) {
        PedidoAgendamentoForm pedido = new PedidoAgendamentoForm();
        pedido.setServico(servico);
        pedido.setProf(prof);
        pedido.setInicio(inicio);
        tela.addAttribute("pedido", pedido);
        tela.addAttribute("resumo", resumo(slug, pedido));
        return "publico/confirmar";
    }

    /**
     * Section 10.3, Post/Redirect/Get: a booking answers 303 to a read-only page, so F5 does not book twice (T19).
     * Format errors go back next to the fields; rule errors go back on top, with the updated slot list.
     */
    @PostMapping("/agendamentos")
    String agendar(@PathVariable String slug,
                   @Valid @ModelAttribute("pedido") PedidoAgendamentoForm pedido,
                   BindingResult erros,
                   HttpSession sessao, HttpServletResponse resposta, Model tela) {
        if (erros.hasFieldErrors("servico") || erros.hasFieldErrors("inicio")) {
            throw new RecursoNaoEncontradoException("Horário");
        }
        if (erros.hasErrors()) {
            resposta.setStatus(HttpStatus.UNPROCESSABLE_ENTITY.value());
            tela.addAttribute("resumo", resumo(slug, pedido));
            return "publico/confirmar";
        }
        try {
            AgendamentoCriado criado = agenda.agendar(pedido.paraPedido(slug));
            AgendamentosDaSessao.registrar(sessao, criado.id());
            return criado.exigeSinal()
                    ? "redirect:/s/{slug}/agendamentos/" + criado.id() + "/sinal"
                    : "redirect:/s/{slug}/agendamentos/" + criado.id() + "/confirmado";
        } catch (RegraNegocioException e) {
            resposta.setStatus(HttpStatus.CONFLICT.value());
            tela.addAttribute("resumo", resumo(slug, pedido));
            tela.addAttribute("erroRegra", e.getMessage());
            // Section 16.3: the updated list shows every professional, so the client sees the nearest options.
            tela.addAttribute("horarios", lista(slug, pedido.getServico(), QUALQUER, pedido.getInicio().toLocalDate()));
            return "publico/confirmar";
        }
    }

    /** RF08: the PIX QR code, the amount and the 15-minute deadline (RN10). */
    @GetMapping("/agendamentos/{id}/sinal")
    String sinal(@PathVariable String slug, @PathVariable long id, HttpSession sessao, Model tela) {
        AgendamentosDaSessao.exigir(sessao, id);
        ResumoAgendamento resumo = agenda.resumoDoAgendamento(slug, id);
        String copiaECola = QrCodePix.copiaECola(resumo.idPix(), resumo.sinal());
        tela.addAttribute("agendamento", AgendamentoDTO.de(resumo));
        tela.addAttribute("copiaECola", copiaECola);
        tela.addAttribute("qrCode", QrCodePix.imagem(copiaECola));
        tela.addAttribute("valorSinal", resumo.sinal().toPlainString());
        tela.addAttribute("pixSimulado", pixSimulado);
        return "publico/sinal";
    }

    /** Polled by HTMX on the deposit page; once paid, HTMX follows {@code HX-Redirect} to the confirmation. */
    @GetMapping("/agendamentos/{id}/sinal/status")
    String statusDoSinal(@PathVariable String slug, @PathVariable long id, HttpSession sessao,
                         HttpServletResponse resposta, Model tela) {
        AgendamentosDaSessao.exigir(sessao, id);
        AgendamentoDTO agendamento = AgendamentoDTO.de(agenda.resumoDoAgendamento(slug, id));
        if (agendamento.confirmado()) {
            resposta.setHeader("HX-Redirect", "/s/" + slug + "/agendamentos/" + id + "/confirmado");
        }
        tela.addAttribute("agendamento", agendamento);
        return "publico/sinal :: status";
    }

    @GetMapping("/agendamentos/{id}/confirmado")
    String confirmado(@PathVariable String slug, @PathVariable long id, HttpSession sessao, Model tela) {
        AgendamentosDaSessao.exigir(sessao, id);
        tela.addAttribute("agendamento", AgendamentoDTO.de(agenda.resumoDoAgendamento(slug, id)));
        return "publico/confirmado";
    }

    private ListaHorariosDTO lista(String slug, long servico, String prof, LocalDate dia) {
        return ListaHorariosDTO.de(slug, servico, prof,
                agenda.horariosDoDia(slug, servico, ParametroProfissional.paraId(prof), dia));
    }

    private ResumoConfirmacaoDTO resumo(String slug, PedidoAgendamentoForm pedido) {
        return ResumoConfirmacaoDTO.de(agenda.resumoParaConfirmar(slug, pedido.getServico(),
                ParametroProfissional.paraId(pedido.getProf()), pedido.getInicio()));
    }

    /** What the visitor chose in the form, to keep the selects as they were. */
    record Escolha(String servico, String prof, String dia) {
    }
}
