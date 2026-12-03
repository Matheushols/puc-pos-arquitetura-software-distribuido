package br.pucminas.rango.business.comando;

import java.math.BigDecimal;

public record NovoEndereco(
        String apelido,
        String logradouro,
        String numero,
        String bairro,
        String cidade,
        String cep,
        BigDecimal latitude,
        BigDecimal longitude) {
}
