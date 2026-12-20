package br.pucminas.balcao.lojas.cadastro;

import java.math.BigDecimal;
import java.time.LocalTime;

public record Loja(int id, String nome, String cidadeUf, BigDecimal latitude, BigDecimal longitude,
                   LocalTime abertura, LocalTime fechamento) {
}
