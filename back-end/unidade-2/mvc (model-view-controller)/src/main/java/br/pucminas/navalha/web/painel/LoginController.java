package br.pucminas.navalha.web.painel;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class LoginController {

    @GetMapping("/painel/login")
    String login() {
        return "painel/login";
    }

    @GetMapping("/painel")
    String inicio() {
        return "redirect:/painel/agenda";
    }
}
