package br.pucminas.rango.presentation.dto;

import java.math.BigDecimal;

public record EnderecoResponse(
        Long id,
        String apelido,
        String logradouro,
        String numero,
        String bairro,
        String cidade,
        String cep,
        BigDecimal latitude,
        BigDecimal longitude) {
}
