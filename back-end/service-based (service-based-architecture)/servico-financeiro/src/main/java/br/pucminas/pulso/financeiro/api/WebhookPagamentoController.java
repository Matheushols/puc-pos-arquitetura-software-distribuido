package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.api.dto.AvisoPagamento;
import br.pucminas.pulso.financeiro.api.dto.PagamentoResponse;
import br.pucminas.pulso.financeiro.dominio.OrigemPagamento;
import br.pucminas.pulso.financeiro.negocio.ResultadoPagamento;
import br.pucminas.pulso.financeiro.negocio.ServicoCobranca;
import br.pucminas.pulso.financeiro.negocio.VerificadorAssinatura;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * RF13: payment notice from the gateway. The signature covers the raw body, so the body is read as text,
 * verified, and only then parsed. A repeated notice answers 200 without recording anything (section 15.4).
 */
@RestController
public class WebhookPagamentoController {

    private final ServicoCobranca cobranca;
    private final VerificadorAssinatura verificador;
    private final ObjectMapper json;
    private final Validator validador;

    public WebhookPagamentoController(ServicoCobranca cobranca, VerificadorAssinatura verificador, ObjectMapper json,
                                      Validator validador) {
        this.cobranca = cobranca;
        this.verificador = verificador;
        this.json = json;
        this.validador = validador;
    }

    @PostMapping("/api/v1/pagamentos/webhook")
    PagamentoResponse receber(@RequestHeader(name = "X-Pulso-Timestamp", required = false) String timestamp,
                              @RequestHeader(name = "X-Pulso-Assinatura", required = false) String assinatura,
                              @RequestBody String corpo) {
        verificador.verificar(timestamp, assinatura, corpo);
        AvisoPagamento aviso = ler(corpo);
        try {
            return PagamentoResponse.de(registrar(aviso));
        } catch (DataIntegrityViolationException corrida) {
            // The same notice arrived twice at the same time: the unique external id decided.
            return PagamentoResponse.de(registrar(aviso));
        }
    }

    private ResultadoPagamento registrar(AvisoPagamento aviso) {
        return cobranca.registrarPagamento(aviso.mensalidadeId(), aviso.pagoEm(), OrigemPagamento.GATEWAY,
                aviso.idExterno(), aviso.valor());
    }

    private AvisoPagamento ler(String corpo) {
        AvisoPagamento aviso;
        try {
            aviso = json.readValue(corpo, AvisoPagamento.class);
        } catch (JsonProcessingException e) {
            throw new AvisoInvalidoException("O corpo do aviso não é um JSON válido.");
        }
        Set<ConstraintViolation<AvisoPagamento>> violacoes = validador.validate(aviso);
        if (!violacoes.isEmpty()) {
            throw new AvisoInvalidoException(violacoes.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
        return aviso;
    }

    /** A signed notice whose fields are missing or invalid (400). */
    public static class AvisoInvalidoException extends RuntimeException {

        AvisoInvalidoException(String mensagem) {
            super(mensagem);
        }
    }
}
