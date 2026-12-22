package br.pucminas.largada.pagamentos.api;

import io.swagger.v3.oas.annotations.tags.Tag;
import br.pucminas.largada.pagamentos.Cobrancas;
import br.pucminas.largada.pagamentos.dados.Pagamento;
import br.pucminas.largada.pagamentos.gateway.AssinaturaDoWebhook;
import br.pucminas.largada.pagamentos.gateway.GatewayIndisponivelException;
import br.pucminas.largada.plataforma.erros.Problema;
import br.pucminas.largada.plataforma.eventos.EventoNaoPublicadoException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.UUID;

@Tag(name = "Pagamentos", description = "Aviso do gateway de pagamento (webhook assinado em X-Assinatura).")
@RestController
class PagamentosController {

    private final Cobrancas cobrancas;
    private final AssinaturaDoWebhook assinatura;
    private final ObjectMapper json;

    PagamentosController(Cobrancas cobrancas, AssinaturaDoWebhook assinatura, ObjectMapper json) {
        this.cobrancas = cobrancas;
        this.assinatura = assinatura;
        this.json = json;
    }

    record PedidoDeCobranca(@NotNull UUID inscricaoId, @NotNull @Positive BigDecimal valor,
                            @NotNull @Pattern(regexp = "PIX|CARTAO") String meio) {
    }

    record CobrancaCriada(String idExterno, String qrCode, String status) {
    }

    /** Internal: the gateway has no route here, and the mesh lets only Inscrições call it (section 11.3). */
    @PostMapping("/interno/cobrancas")
    CobrancaCriada cobrar(@Valid @RequestBody PedidoDeCobranca pedido) {
        Pagamento pagamento = cobrancas.cobrar(pedido.inscricaoId(), pedido.valor(), pedido.meio());
        return new CobrancaCriada(pagamento.idExterno(), pagamento.qrCode(), pagamento.status().name());
    }

    record Notificacao(String idExterno, String status) {
    }

    /** The body is read raw, because the signature covers the exact bytes the gateway sent. */
    @PostMapping("/api/pagamentos/webhooks")
    ResponseEntity<Void> notificar(@RequestBody byte[] corpo,
                                   @RequestHeader(value = "X-Assinatura", required = false) String assinado) throws IOException {
        if (!assinatura.confere(corpo, assinado)) {
            throw new Problema(HttpStatus.UNAUTHORIZED, "assinatura-invalida", "Notificação sem assinatura válida.");
        }
        Notificacao notificacao = json.readValue(corpo, Notificacao.class);
        if (!"PAGA".equals(notificacao.status())) {
            return ResponseEntity.noContent().build();
        }
        if (!cobrancas.confirmar(notificacao.idExterno())) {
            throw Problema.naoEncontrado("Cobrança desconhecida.");
        }
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> gatewayFora(GatewayIndisponivelException erro) {
        return new Problema(HttpStatus.SERVICE_UNAVAILABLE, "gateway-indisponivel", erro.getMessage())
                .com("retryAfter", 30).resposta();
    }

    /** The gateway repeats the notification on any error, which repeats the publication. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> eventoPendente(EventoNaoPublicadoException erro) {
        return new Problema(HttpStatus.SERVICE_UNAVAILABLE, "evento-pendente", "Confirmação não registrada; tente de novo.")
                .com("retryAfter", 5).resposta();
    }
}
