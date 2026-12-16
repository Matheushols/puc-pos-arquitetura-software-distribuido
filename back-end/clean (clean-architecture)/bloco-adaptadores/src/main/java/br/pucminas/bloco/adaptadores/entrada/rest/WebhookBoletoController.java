package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.PedidoPagamento;
import br.pucminas.bloco.casosdeuso.cobranca.RegistrarPagamento;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Section 15.4: the provider says a boleto was paid. The signature is checked on the raw body, the provider's
 * format (cents, snake case) is translated here, and the use case gets a plain {@code PedidoPagamento}.
 */
@RestController
public class WebhookBoletoController {

    record AvisoDoProvedor(String evento,
                           @JsonProperty("nosso_numero") String nossoNumero,
                           @JsonProperty("pago_em") String pagoEm,
                           @JsonProperty("valor_centavos") Long valorCentavos) {
    }

    private static final String BOLETO_PAGO = "boleto.pago";

    private final RegistrarPagamento registrarPagamento;
    private final VerificadorDeAssinatura verificador;
    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public WebhookBoletoController(RegistrarPagamento registrarPagamento, VerificadorDeAssinatura verificador) {
        this.registrarPagamento = registrarPagamento;
        this.verificador = verificador;
    }

    @PostMapping("/webhooks/boletos")
    public ResponseEntity<?> receber(@RequestHeader(name = VerificadorDeAssinatura.CABECALHO, required = false)
                                     String assinatura, @RequestBody String corpo) throws JsonProcessingException {
        if (!verificador.confere(corpo, assinatura)) {
            return Problemas.de(HttpStatus.UNAUTHORIZED, "assinatura-invalida", "Assinatura do webhook inválida");
        }
        AvisoDoProvedor aviso = json.readValue(corpo, AvisoDoProvedor.class);
        if (!BOLETO_PAGO.equals(aviso.evento())) {
            return ResponseEntity.ok(Map.of("resultado", "ignorado"));
        }
        if (aviso.valorCentavos() == null || aviso.nossoNumero() == null) {
            throw new Entradas.EntradaInvalida("aviso de pagamento incompleto");
        }
        var apresentador = new ApresentadorPagamentoJson();
        registrarPagamento.executar(new PedidoPagamento(aviso.nossoNumero(), Entradas.data(aviso.pagoEm()),
                Entradas.dinheiro(BigDecimal.valueOf(aviso.valorCentavos(), 2))), apresentador);
        return apresentador.resposta();
    }
}
