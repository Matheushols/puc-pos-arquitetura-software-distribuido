package br.pucminas.navalha.web.publico;

import br.pucminas.navalha.AssinaturaHmac;
import br.pucminas.navalha.NavalhaProperties;
import br.pucminas.navalha.modelo.dados.ResultadoPagamento;
import br.pucminas.navalha.modelo.excecoes.RecursoNaoEncontradoException;
import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Section 15: the only JSON endpoint, called by the PIX provider. The body is checked against its HMAC signature
 * before anything is read from it (section 18).
 */
@RestController
class SinalWebhookController {

    static final String CABECALHO_ASSINATURA = "X-Assinatura";

    record NotificacaoPix(String idPix, BigDecimal valor, String status) {
    }

    private final ServicoAgenda agenda;
    private final ObjectMapper json;
    private final String segredo;

    SinalWebhookController(ServicoAgenda agenda, ObjectMapper json, NavalhaProperties propriedades) {
        this.agenda = agenda;
        this.json = json;
        this.segredo = propriedades.pix().segredoWebhook();
    }

    @PostMapping(path = "/webhooks/pix", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Map<String, String>> receber(@RequestBody String corpo,
                                                @RequestHeader(value = CABECALHO_ASSINATURA, required = false) String assinatura)
            throws JsonProcessingException {
        if (!AssinaturaHmac.confere(segredo, corpo, assinatura)) {
            return ResponseEntity.status(401).body(Map.of("erro", "assinatura inválida"));
        }
        NotificacaoPix notificacao = json.readValue(corpo, NotificacaoPix.class);
        if (!"PAGO".equals(notificacao.status())) {
            return ResponseEntity.ok(Map.of("resultado", "IGNORADO"));
        }
        ResultadoPagamento resultado = agenda.confirmarSinal(notificacao.idPix(), notificacao.valor());
        return ResponseEntity.ok(Map.of("resultado", resultado.name()));
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<Map<String, String>> naoEncontrado(RecursoNaoEncontradoException e) {
        return ResponseEntity.status(404).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(RegraNegocioException.class)
    ResponseEntity<Map<String, String>> recusado(RegraNegocioException e) {
        return ResponseEntity.status(422).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(JsonProcessingException.class)
    ResponseEntity<Map<String, String>> invalido(JsonProcessingException e) {
        return ResponseEntity.badRequest().body(Map.of("erro", "corpo inválido"));
    }
}
