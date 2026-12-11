package br.pucminas.aval.solicitacoes.aplicacao;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NovoPedido(String cpf, String nome, LocalDate nascimento, String email, String telefone,
                         BigDecimal valor, int prazoMeses, BigDecimal renda, String chavePix) {
}
