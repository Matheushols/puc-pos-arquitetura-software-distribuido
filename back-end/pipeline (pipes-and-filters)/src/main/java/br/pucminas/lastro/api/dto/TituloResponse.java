package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.TipoTitulo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TituloResponse(long id, ContatoRef contato, TipoTitulo tipo, String descricao, String categoria,
                             BigDecimal valor, LocalDate vencimento, StatusTitulo status, LocalDate dataPagamento) {

    public record ContatoRef(long id, String nome) {
    }
}
