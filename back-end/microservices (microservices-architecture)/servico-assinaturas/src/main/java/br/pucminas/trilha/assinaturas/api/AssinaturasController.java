package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.assinaturas.aplicacao.Assinaturas;
import br.pucminas.trilha.assinaturas.dominio.Assinatura;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/assinaturas")
@Tag(name = "Assinaturas")
public class AssinaturasController {

    private final Assinaturas assinaturas;

    public AssinaturasController(Assinaturas assinaturas) {
        this.assinaturas = assinaturas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Assina o plano mensal de R$ 49,90. O resultado da cobrança chega pelo gateway de pagamento")
    public AssinaturaResposta assinar(@AuthenticationPrincipal Jwt token,
                                      @RequestBody(required = false) PedidoDePagamento pedido) {
        return AssinaturaResposta.de(assinaturas.assinar(token.getSubject(), PedidoDePagamento.cartao(pedido)));
    }

    @GetMapping("/minha")
    @Operation(summary = "A assinatura mais recente do aluno")
    public AssinaturaResposta minha(@AuthenticationPrincipal Jwt token) {
        return AssinaturaResposta.de(assinaturas.doAluno(token.getSubject()));
    }

    @PostMapping("/{id}/cancelamento")
    @Operation(summary = "Cancela: o acesso continua até o fim do período pago")
    public AssinaturaResposta cancelar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return AssinaturaResposta.de(assinaturas.cancelar(id, token.getSubject()));
    }

    @PostMapping("/{id}/reembolso")
    @Operation(summary = "Reembolso integral em até 7 dias da contratação (RN05)")
    public AssinaturaResposta reembolsar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return AssinaturaResposta.de(assinaturas.reembolsar(id, token.getSubject()));
    }

    @PostMapping("/{id}/reativacao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Paga de novo uma assinatura suspensa por inadimplência (RN06)")
    public AssinaturaResposta reativar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                       @RequestBody(required = false) PedidoDePagamento pedido) {
        return AssinaturaResposta.de(assinaturas.reativar(id, token.getSubject(), PedidoDePagamento.cartao(pedido)));
    }

    public record AssinaturaResposta(UUID id, String status, BigDecimal valor, LocalDate inicio,
                                     LocalDate proximaCobranca, LocalDate proximaTentativa) {
        static AssinaturaResposta de(Assinatura a) {
            return new AssinaturaResposta(a.id(), a.status().name(), a.valor(), a.inicio(), a.proximaCobranca(),
                    a.proximaTentativa());
        }
    }
}
