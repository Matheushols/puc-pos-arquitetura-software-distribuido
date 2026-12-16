package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.Cancelamento;
import br.pucminas.hospeda.dominio.Reserva;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The booking as partners see it, with the links of section 9.8. */
public record ReservaDTO(String codigo, String status, String hotelId, String tipo, LocalDate chegada,
                         LocalDate saida, int noites, int adultos, HospedeDTO hospede,
                         List<DisponibilidadeDTO.DiariaDTO> diarias, BigDecimal subtotal, BigDecimal taxaServico,
                         BigDecimal total, String moeda, OffsetDateTime cancelamentoGratisAte,
                         CancelamentoDTO cancelamento, BigDecimal multaNoShow, Instant criadaEm,
                         @JsonProperty("_links") Map<String, Link> links) {

    public static ReservaDTO de(Reserva reserva, OffsetDateTime cancelamentoGratisAte) {
        String self = caminho(reserva.codigo());
        Map<String, Link> links = new LinkedHashMap<>();
        links.put("self", Link.para(self));
        if (reserva.podeSerCancelada()) {
            // The link only shows while the booking can still be cancelled.
            links.put("cancelamento", Link.post(self + "/cancelamento"));
        }
        links.put("hotel", Link.para("/v1/hoteis/" + reserva.hotelId()));
        Cancelamento c = reserva.cancelamento();
        return new ReservaDTO(reserva.codigo(), reserva.status().name(), reserva.hotelId(), reserva.tipo(),
                reserva.estadia().chegada(), reserva.estadia().saida(), reserva.noites(), reserva.adultos(),
                HospedeDTO.de(reserva.hospede()),
                reserva.diarias().stream().map(DisponibilidadeDTO.DiariaDTO::de).toList(),
                reserva.preco().subtotal(), reserva.preco().taxaServico(), reserva.preco().total(), "BRL",
                reserva.podeSerCancelada() ? cancelamentoGratisAte : null,
                c == null ? null : CancelamentoDTO.de(reserva.codigo(), c), reserva.multaNoShow(),
                reserva.criadaEm(), links);
    }

    public static String caminho(String codigo) {
        return "/v1/reservas/" + codigo;
    }

    public static String etag(Reserva reserva) {
        return "\"v" + reserva.versao() + "\"";
    }
}
