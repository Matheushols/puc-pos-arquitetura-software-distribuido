package br.pucminas.volta.carteira.api;

import br.pucminas.volta.carteira.aplicacao.Saques;
import br.pucminas.volta.carteira.dominio.Saque;
import br.pucminas.volta.carteira.dominio.StatusSaque;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** RF08. 202: the PIX is paid later; the answer only says the request was accepted and debited. */
@RestController
@RequestMapping("/api/v1/usuarios/{usuarioId}/saques")
public class SaqueController {

    private final Saques saques;

    public SaqueController(Saques saques) {
        this.saques = saques;
    }

    public record PedidoDeSaque(@NotNull BigDecimal valor) {
    }

    public record SaqueDoUsuario(UUID saqueId, BigDecimal valor, StatusSaque status, String motivoFalha,
                                 Instant solicitadoEm, Instant concluidoEm) {

        static SaqueDoUsuario de(Saque saque) {
            return new SaqueDoUsuario(saque.id(), saque.valor(), saque.status(), saque.motivoFalha(),
                    saque.solicitadoEm(), saque.concluidoEm());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SaqueDoUsuario solicitar(@PathVariable UUID usuarioId, @Valid @RequestBody PedidoDeSaque pedido) {
        return SaqueDoUsuario.de(saques.solicitar(usuarioId, pedido.valor()));
    }

    @GetMapping
    public List<SaqueDoUsuario> listar(@PathVariable UUID usuarioId) {
        return saques.doUsuario(usuarioId).stream().map(SaqueDoUsuario::de).toList();
    }
}
