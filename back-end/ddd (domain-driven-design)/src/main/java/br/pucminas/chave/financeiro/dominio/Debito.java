package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Dinheiro;
import org.jmolecules.ddd.annotation.ValueObject;

/** One item deducted from the deposit. */
@ValueObject
public record Debito(String descricao, Dinheiro valor) {
}
