package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.Hotel;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public record HotelDTO(String id, String nome, String cidade, String uf, String fuso, BigDecimal taxaServicoPct,
                       int diasCancelamentoGratis, @JsonProperty("_links") Map<String, Link> links) {

    public static HotelDTO de(Hotel hotel) {
        String self = "/v1/hoteis/" + hotel.id();
        Map<String, Link> links = new LinkedHashMap<>();
        links.put("self", Link.para(self));
        links.put("tiposQuarto", Link.para(self + "/tipos-quarto"));
        links.put("disponibilidade", Link.para(self + "/disponibilidade{?chegada,saida,adultos}"));
        return new HotelDTO(hotel.id(), hotel.nome(), hotel.cidade(), hotel.uf(), hotel.fuso().getId(),
                hotel.taxaServicoPct(), hotel.diasCancelamentoGratis(), links);
    }
}
