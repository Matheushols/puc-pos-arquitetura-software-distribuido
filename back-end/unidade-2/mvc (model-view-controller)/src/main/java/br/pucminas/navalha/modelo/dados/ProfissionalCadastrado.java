package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record ProfissionalCadastrado(long id, String nome, BigDecimal percentualComissao, boolean ativo,
                                     Set<Long> servicoIds, List<String> servicos) {
}
