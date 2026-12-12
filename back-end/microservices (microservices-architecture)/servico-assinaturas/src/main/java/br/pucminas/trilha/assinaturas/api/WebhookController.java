package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.assinaturas.aplicacao.RetornoDoPagamento;
import br.pucminas.trilha.assinaturas.pagamento.AssinaturaDoWebhook;
import br.pucminas.trilha.assinaturas.pagamento.PagamentoProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/** The only public route that changes data: the signature replaces the token (section 9.1). */
@RestController
@Tag(name = "Gateway de pagamento")
public class WebhookController {

    private final RetornoDoPagamento retorno;
    private final PagamentoProperties propriedades;
    private final ObjectMapper json;

    public WebhookController(RetornoDoPagamento retorno, PagamentoProperties propriedades, ObjectMapper json) {
        this.retorno = retorno;
        this.propriedades = propriedades;
        this.json = json;
    }

    @PostMapping("/api/v1/pagamentos/webhook")
    @Operation(summary = "Resultado de uma cobrança, assinado com HMAC-SHA256")
    public ResponseEntity<?> receber(@RequestBody String corpo,
                                     @RequestHeader(name = AssinaturaDoWebhook.CABECALHO, required = false) String assinatura)
            throws IOException {
        if (!AssinaturaDoWebhook.valida(propriedades.segredoWebhook(), corpo, assinatura)) {
            ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                    "Assinatura do gateway de pagamento ausente ou inválida.");
            problema.setTitle("Webhook não autenticado");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problema);
        }
        JsonNode aviso = json.readTree(corpo);
        String situacao = aviso.path("situacao").asText();
        if (!situacao.equals("APROVADA") && !situacao.equals("RECUSADA")) {
            throw new IllegalArgumentException("Situação desconhecida: " + situacao);
        }
        boolean aplicado = retorno.registrar(aviso.path("idGateway").asText(), situacao.equals("APROVADA"),
                aviso.path("motivo").asText(null));
        return ResponseEntity.ok(Map.of("aplicado", aplicado));
    }
}
