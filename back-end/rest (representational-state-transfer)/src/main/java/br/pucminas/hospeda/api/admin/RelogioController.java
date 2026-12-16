package br.pucminas.hospeda.api.admin;

import br.pucminas.hospeda.plataforma.relogio.RelogioAjustavel;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

/** Section 21.6: moves the clock to walk through May 2027 in a few minutes. Docker profile only. */
@Hidden
@RestController
@RequestMapping("/admin/relogio")
@ConditionalOnProperty(name = "hospeda.relogio.ajustavel", havingValue = "true")
class RelogioController {

    private final RelogioAjustavel relogio;

    RelogioController(RelogioAjustavel relogio) {
        this.relogio = relogio;
    }

    record Agora(OffsetDateTime agora) {
    }

    @GetMapping
    Agora agora() {
        return new Agora(OffsetDateTime.now(relogio));
    }

    @PostMapping
    Agora ajustar(@RequestBody Agora pedido) {
        relogio.ajustarPara(pedido.agora().toInstant());
        return agora();
    }
}
