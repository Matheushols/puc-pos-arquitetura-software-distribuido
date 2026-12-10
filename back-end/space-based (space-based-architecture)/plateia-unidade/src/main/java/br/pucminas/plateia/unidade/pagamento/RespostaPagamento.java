package br.pucminas.plateia.unidade.pagamento;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/** Answers of the payment start (202) and of the webhook (200). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RespostaPagamento(String idPagamento, String reservaId, BigDecimal valor, Resultado resultado,
                                List<String> ingressos, String mensagem) {

    public enum Resultado { PENDENTE, VENDIDA, ESTORNADA, RECUSADO }
}
