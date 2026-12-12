package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;
import java.util.Set;

/** RF03: the professional, the services they do and the commission percentage. */
public record DadosProfissional(String nome, BigDecimal percentualComissao, boolean ativo, Set<Long> servicoIds) {
}
