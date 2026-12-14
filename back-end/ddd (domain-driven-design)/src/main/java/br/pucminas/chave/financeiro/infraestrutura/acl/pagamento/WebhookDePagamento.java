package br.pucminas.chave.financeiro.infraestrutura.acl.pagamento;

import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.aplicacao.Recebimentos;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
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

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Section 8, anticorruption layer of the (simulated) payment provider: amounts in cents, English field names and
 * its own charge reference become a payment of the Chave model.
 */
@RestController
class WebhookDePagamento {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EventoDoProvedor(String event, @JsonProperty("charge_id") String chargeId,
                            @JsonProperty("paid_at") LocalDate paidAt, @JsonProperty("amount_cents") long amountCents) {
    }

    private final VerificadorDeAssinatura verificador;
    private final ObjectMapper json;
    private final Recebimentos recebimentos;

    WebhookDePagamento(VerificadorDeAssinatura verificador, ObjectMapper json, Recebimentos recebimentos) {
        this.verificador = verificador;
        this.json = json;
        this.recebimentos = recebimentos;
    }

    @PostMapping("/webhooks/pagamento")
    ResponseEntity<Void> receber(@RequestBody String corpo,
                                 @RequestHeader(value = VerificadorDeAssinatura.CABECALHO, required = false)
                                 String assinatura) throws JsonProcessingException {
        if (!verificador.confere(corpo, assinatura)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        EventoDoProvedor evento = json.readValue(corpo, EventoDoProvedor.class);
        if (!"charge.paid".equals(evento.event())) return ResponseEntity.accepted().build();
        recebimentos.registrarPagamento(CobrancaId.de(evento.chargeId()), evento.paidAt(),
                Dinheiro.de(BigDecimal.valueOf(evento.amountCents(), 2)));
        return ResponseEntity.accepted().build();
    }
}
