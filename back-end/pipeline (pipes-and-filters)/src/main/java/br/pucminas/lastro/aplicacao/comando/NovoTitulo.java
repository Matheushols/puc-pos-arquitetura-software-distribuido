package br.pucminas.lastro.aplicacao.comando;

import br.pucminas.lastro.dominio.TipoTitulo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NovoTitulo(long contatoId, TipoTitulo tipo, String descricao, String categoria, BigDecimal valor,
                         LocalDate vencimento) {
}
