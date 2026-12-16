package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.Cancelamento;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** Section 9.2: the cancellation is a resource of its own, created by POST and readable afterwards. */
public record CancelamentoDTO(String reserva, Instant em, BigDecimal multa, String moeda, String motivo,
                              @JsonProperty("_links") Map<String, Link> links) {

    public static CancelamentoDTO de(String codigo, Cancelamento cancelamento) {
        return new CancelamentoDTO(codigo, cancelamento.em(), cancelamento.multa(), "BRL", cancelamento.motivo(),
                Map.of("reserva", Link.para(ReservaDTO.caminho(codigo))));
    }
}
