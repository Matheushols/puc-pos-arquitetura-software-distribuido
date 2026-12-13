package br.pucminas.navalha.web.painel;

import br.pucminas.navalha.modelo.dados.Operador;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.servicos.ServicoCadastro;
import br.pucminas.navalha.web.form.BloqueioForm;
import br.pucminas.navalha.web.form.JornadaForm;
import br.pucminas.navalha.web.form.ProfissionalForm;
import br.pucminas.navalha.web.form.SalaoForm;
import br.pucminas.navalha.web.form.ServicoForm;
import br.pucminas.navalha.web.seguranca.UsuarioNavalha;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.ZoneId;
import java.util.function.Function;

/**
 * RF01 to RF05: forms for the salon, services, professionals, journeys and blocks. Every POST answers 303 (PRG);
 * errors return to the same form with the message next to the field, or on top for business rules.
 */
@Controller
@RequestMapping("/painel")
class CadastroController {

    private static final String SALVO = "Alterações salvas.";

    private final ServicoCadastro cadastro;

    CadastroController(ServicoCadastro cadastro) {
        this.cadastro = cadastro;
    }

    // ---------------------------------------------------------------- salon (RF01)

    @GetMapping("/salao")
    String salao(@AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("salao", SalaoForm.de(cadastro.salao(usuario.operador())));
        return formularioDoSalao(tela);
    }

    @PostMapping("/salao")
    String salvarSalao(@Valid @ModelAttribute("salao") SalaoForm form, BindingResult erros,
                       @AuthenticationPrincipal UsuarioNavalha usuario, Model tela, RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            return formularioDoSalao(tela);
        }
        return salvar(() -> cadastro.atualizarSalao(usuario.operador(), form.paraDados()), "redirect:/painel/salao",
                tela, redirecionamento, this::formularioDoSalao);
    }

    private String formularioDoSalao(Model tela) {
        tela.addAttribute("fusos", ZoneId.getAvailableZoneIds().stream().filter(z -> z.startsWith("America/")).sorted().toList());
        return "painel/cadastros/salao";
    }

    // ---------------------------------------------------------------- services (RF02)

    @GetMapping("/servicos")
    String servicos(@AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("servicos", cadastro.servicos(usuario.operador()));
        return "painel/cadastros/servicos";
    }

    @GetMapping("/servicos/novo")
    String novoServico(Model tela) {
        tela.addAttribute("servico", new ServicoForm());
        return "painel/cadastros/servico-form";
    }

    @PostMapping("/servicos")
    String criarServico(@Valid @ModelAttribute("servico") ServicoForm form, BindingResult erros,
                        @AuthenticationPrincipal UsuarioNavalha usuario, Model tela, RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            return "painel/cadastros/servico-form";
        }
        cadastro.criarServico(usuario.operador(), form.paraDados());
        redirecionamento.addFlashAttribute("sucesso", "Serviço cadastrado.");
        return "redirect:/painel/servicos";
    }

    @GetMapping("/servicos/{id}")
    String editarServico(@PathVariable long id, @AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("servico", ServicoForm.de(cadastro.servico(usuario.operador(), id)));
        tela.addAttribute("servicoId", id);
        return "painel/cadastros/servico-form";
    }

    @PostMapping("/servicos/{id}")
    String atualizarServico(@PathVariable long id, @Valid @ModelAttribute("servico") ServicoForm form,
                            BindingResult erros, @AuthenticationPrincipal UsuarioNavalha usuario, Model tela,
                            RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            tela.addAttribute("servicoId", id);
            return "painel/cadastros/servico-form";
        }
        cadastro.atualizarServico(usuario.operador(), id, form.paraDados());
        redirecionamento.addFlashAttribute("sucesso", SALVO);
        return "redirect:/painel/servicos";
    }

    // ---------------------------------------------------------------- professionals (RF03)

    @GetMapping("/profissionais")
    String profissionais(@AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("profissionais", cadastro.profissionais(usuario.operador()));
        return "painel/cadastros/profissionais";
    }

    @GetMapping("/profissionais/novo")
    String novoProfissional(@AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("profissional", new ProfissionalForm());
        return formularioDoProfissional(usuario.operador(), tela);
    }

    @PostMapping("/profissionais")
    String criarProfissional(@Valid @ModelAttribute("profissional") ProfissionalForm form, BindingResult erros,
                             @AuthenticationPrincipal UsuarioNavalha usuario, Model tela,
                             RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            return formularioDoProfissional(usuario.operador(), tela);
        }
        cadastro.criarProfissional(usuario.operador(), form.paraDados());
        redirecionamento.addFlashAttribute("sucesso", "Profissional cadastrado.");
        return "redirect:/painel/profissionais";
    }

    @GetMapping("/profissionais/{id}")
    String editarProfissional(@PathVariable long id, @AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("profissional", ProfissionalForm.de(cadastro.profissional(usuario.operador(), id)));
        tela.addAttribute("profissionalId", id);
        return formularioDoProfissional(usuario.operador(), tela);
    }

    @PostMapping("/profissionais/{id}")
    String atualizarProfissional(@PathVariable long id, @Valid @ModelAttribute("profissional") ProfissionalForm form,
                                 BindingResult erros, @AuthenticationPrincipal UsuarioNavalha usuario, Model tela,
                                 RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            tela.addAttribute("profissionalId", id);
            return formularioDoProfissional(usuario.operador(), tela);
        }
        cadastro.atualizarProfissional(usuario.operador(), id, form.paraDados());
        redirecionamento.addFlashAttribute("sucesso", SALVO);
        return "redirect:/painel/profissionais";
    }

    private String formularioDoProfissional(Operador operador, Model tela) {
        tela.addAttribute("opcoesServicos", cadastro.opcoesDeServico(operador));
        return "painel/cadastros/profissional-form";
    }

    // ---------------------------------------------------------------- weekly journey (RF04)

    @GetMapping("/profissionais/{id}/jornada")
    String jornada(@PathVariable long id, @AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        var semana = cadastro.jornada(usuario.operador(), id);
        tela.addAttribute("jornada", JornadaForm.de(semana));
        tela.addAttribute("profissionalNome", semana.profissional());
        tela.addAttribute("profissionalId", id);
        return "painel/cadastros/jornada";
    }

    @PostMapping("/profissionais/{id}/jornada")
    String salvarJornada(@PathVariable long id, @Valid @ModelAttribute("jornada") JornadaForm form, BindingResult erros,
                         @AuthenticationPrincipal UsuarioNavalha usuario, Model tela,
                         RedirectAttributes redirecionamento) {
        tela.addAttribute("profissionalId", id);
        tela.addAttribute("profissionalNome", cadastro.profissional(usuario.operador(), id).nome());
        if (erros.hasErrors()) {
            return "painel/cadastros/jornada";
        }
        return salvar(() -> cadastro.salvarJornada(usuario.operador(), id, form.paraDados()),
                "redirect:/painel/profissionais/{id}/jornada", tela, redirecionamento, t -> "painel/cadastros/jornada");
    }

    // ---------------------------------------------------------------- blocks (RF05)

    @GetMapping("/bloqueios")
    String bloqueios(@AuthenticationPrincipal UsuarioNavalha usuario, Model tela) {
        tela.addAttribute("bloqueio", new BloqueioForm());
        return paginaDeBloqueios(usuario.operador(), tela);
    }

    @PostMapping("/bloqueios")
    String criarBloqueio(@Valid @ModelAttribute("bloqueio") BloqueioForm form, BindingResult erros,
                         @AuthenticationPrincipal UsuarioNavalha usuario, Model tela,
                         RedirectAttributes redirecionamento) {
        if (erros.hasErrors()) {
            return paginaDeBloqueios(usuario.operador(), tela);
        }
        return salvar(() -> cadastro.criarBloqueio(usuario.operador(), form.paraDados()), "redirect:/painel/bloqueios",
                tela, redirecionamento, t -> paginaDeBloqueios(usuario.operador(), t));
    }

    @PostMapping("/bloqueios/{id}/remover")
    String removerBloqueio(@PathVariable long id, @AuthenticationPrincipal UsuarioNavalha usuario,
                           RedirectAttributes redirecionamento) {
        cadastro.removerBloqueio(usuario.operador(), id);
        redirecionamento.addFlashAttribute("sucesso", "Bloqueio removido.");
        return "redirect:/painel/bloqueios";
    }

    private String paginaDeBloqueios(Operador operador, Model tela) {
        tela.addAttribute("bloqueios", cadastro.bloqueiosFuturos(operador));
        tela.addAttribute("opcoesProfissionais", cadastro.opcoesDeProfissional(operador));
        return "painel/cadastros/bloqueios";
    }

    // ---------------------------------------------------------------- helpers

    /** Runs the model action; a business rule error goes back to the form with the message on top. */
    private static String salvar(Runnable acao, String destino, Model tela, RedirectAttributes redirecionamento,
                                 Function<Model, String> formulario) {
        try {
            acao.run();
            redirecionamento.addFlashAttribute("sucesso", SALVO);
            return destino;
        } catch (RegraNegocioException e) {
            tela.addAttribute("erroRegra", e.getMessage());
            return formulario.apply(tela);
        }
    }
}
