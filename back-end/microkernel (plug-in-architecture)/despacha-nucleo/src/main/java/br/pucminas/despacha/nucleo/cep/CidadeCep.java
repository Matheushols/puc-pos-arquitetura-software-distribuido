package br.pucminas.despacha.nucleo.cep;

import java.math.BigDecimal;

public record CidadeCep(String nome, String uf, boolean capital, BigDecimal latitude, BigDecimal longitude) {
}
