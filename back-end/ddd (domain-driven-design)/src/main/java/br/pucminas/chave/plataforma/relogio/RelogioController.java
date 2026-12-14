package br.pucminas.chave.plataforma.relogio;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;

/** Section 22.7: moves the clock to walk through 18 months of a lease in a few minutes. Docker profile only. */
@RestController
@RequestMapping("/admin/relogio")
@ConditionalOnProperty(name = "chave.relogio.ajustavel", havingValue = "true")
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
