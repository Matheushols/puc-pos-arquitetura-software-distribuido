package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.CategoriaRestaurante;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalTime;

public record RestauranteResponse(
        Long id,
        String nome,
        String cnpj,
        CategoriaRestaurante categoria,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal raioEntregaKm,
        BigDecimal pedidoMinimo,
        BigDecimal taxaBase,
        BigDecimal valorPorKm,
        @JsonFormat(pattern = "HH:mm") LocalTime abertura,
        @JsonFormat(pattern = "HH:mm") LocalTime fechamento,
        boolean pausado,
        boolean aberto,
        BigDecimal notaMedia,
        int totalAvaliacoes) {
}
