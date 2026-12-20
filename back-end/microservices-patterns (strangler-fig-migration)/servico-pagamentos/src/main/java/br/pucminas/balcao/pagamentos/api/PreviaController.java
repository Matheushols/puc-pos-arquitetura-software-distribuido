package br.pucminas.balcao.pagamentos.api;

import br.pucminas.balcao.pagamentos.aplicacao.Pagamentos;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/** For Lojas, at the counter. */
@RestController
class PreviaController {

    private final Pagamentos pagamentos;

    PreviaController(Pagamentos pagamentos) {
        this.pagamentos = pagamentos;
    }

    @GetMapping("/pagamentos/{pedidoId}/previa")
    Pagamentos.Previa previa(@PathVariable UUID pedidoId, @RequestParam(defaultValue = "") List<String> semReceita) {
        return pagamentos.previa(pedidoId, semReceita)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pagamento não está em aberto."));
    }
}
