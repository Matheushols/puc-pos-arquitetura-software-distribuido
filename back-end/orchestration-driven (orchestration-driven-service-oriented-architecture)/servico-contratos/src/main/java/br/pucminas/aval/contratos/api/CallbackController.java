package br.pucminas.aval.contratos.api;

import br.pucminas.aval.comum.erros.TratadorDeErrosComum;
import br.pucminas.aval.contratos.aplicacao.Contratos;
import br.pucminas.aval.contratos.assinatura.AssinaturaDoCallback;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/** RF07. The body is read as bytes: the signature covers the exact body the provider sent. */
@RestController
@Tag(name = "Assinatura")
public class CallbackController {

    static final String ASSINATURA = "X-Assinatura";

    private final Contratos contratos;
    private final AssinaturaDoCallback assinatura;
    private final ObjectMapper json;

    public CallbackController(Contratos contratos, AssinaturaDoCallback assinatura, ObjectMapper json) {
        this.contratos = contratos;
        this.assinatura = assinatura;
        this.json = json;
    }

    @PostMapping("/api/v1/assinaturas/callback")
    @Operation(summary = "Callback do provedor de assinatura (RF07)",
            description = "Corpo {\"envelopeId\": \"...\", \"status\": \"ASSINADO\"}, assinado com HMAC-SHA256.")
    public ResponseEntity<?> receber(
            @Parameter(description = "sha256=<HMAC-SHA256 do corpo com o SEGREDO_CALLBACK>")
            @RequestHeader(value = ASSINATURA, required = false) String cabecalho,
            // Read as bytes for the HMAC, but documented as the JSON the provider sends.
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    mediaType = "application/json", schema = @Schema(implementation = Evento.class),
                    examples = @ExampleObject("{\"envelopeId\":\"env-<pedidoId>\",\"status\":\"ASSINADO\"}")))
            @RequestBody byte[] corpo) throws IOException {
        if (!assinatura.valida(corpo, cabecalho)) {
            ProblemDetail problema = TratadorDeErrosComum.problema(HttpStatus.UNAUTHORIZED, "Callback não autenticado",
                    "Assinatura ausente ou inválida.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problema);
        }
        Evento evento = json.readValue(corpo, Evento.class);
        if ("ASSINADO".equals(evento.status())) {
            contratos.assinaturaConcluida(evento.envelopeId());
        }
        return ResponseEntity.ok().build();
    }

    public record Evento(String envelopeId, String status) {
    }
}
