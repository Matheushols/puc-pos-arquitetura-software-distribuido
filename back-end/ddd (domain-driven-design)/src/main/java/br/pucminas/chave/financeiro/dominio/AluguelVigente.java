package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

import java.time.LocalDate;

/** The rent in force from a date on: the initial one and each review. */
@ValueObject
public record AluguelVigente(LocalDate desde, Dinheiro valor) {
}
