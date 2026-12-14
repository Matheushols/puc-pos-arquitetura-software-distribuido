package br.pucminas.chave.locacao.infraestrutura.acl.assinatura;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.locacao.aplicacao.Contratacao;
import br.pucminas.chave.plataforma.webhooks.VerificadorDeAssinatura;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Section 11.6, steps 1 and 2: the provider's callback, in the provider's format, becomes a signature of the
 * Chave model. Unsigned or forged requests stop here (section 20).
 */
@RestController
class WebhookDeAssinatura {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EventoDoProvedor(String event, @JsonProperty("envelope_id") String envelopeId, String reference,
                            Signer signer) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Signer(String role) {
    }

    private final VerificadorDeAssinatura verificador;
    private final ObjectMapper json;
    private final Contratacao contratacao;

    WebhookDeAssinatura(VerificadorDeAssinatura verificador, ObjectMapper json, Contratacao contratacao) {
        this.verificador = verificador;
        this.json = json;
        this.contratacao = contratacao;
    }

    @PostMapping("/webhooks/assinatura")
    ResponseEntity<Void> receber(@RequestBody String corpo,
                                 @RequestHeader(value = VerificadorDeAssinatura.CABECALHO, required = false)
                                 String assinatura) throws JsonProcessingException {
        if (!verificador.confere(corpo, assinatura)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        EventoDoProvedor evento = json.readValue(corpo, EventoDoProvedor.class);
        if (!"signer.completed".equals(evento.event()) || evento.signer() == null) {
            return ResponseEntity.accepted().build();
        }
        PapelNoProvedor.paraSignatario(evento.signer().role()).ifPresent(signatario ->
                contratacao.registrarAssinatura(ContratoId.de(evento.reference()), signatario));
        return ResponseEntity.accepted().build();
    }
}
