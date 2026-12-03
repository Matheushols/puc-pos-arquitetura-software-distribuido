package br.pucminas.rango.business.comando;

import br.pucminas.rango.model.CategoriaRestaurante;

import java.math.BigDecimal;
import java.time.LocalTime;

public record NovoRestaurante(
        String nome,
        String cnpj,
        CategoriaRestaurante categoria,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal raioEntregaKm,
        BigDecimal pedidoMinimo,
        BigDecimal taxaBase,
        BigDecimal valorPorKm,
        LocalTime abertura,
        LocalTime fechamento) {
}
