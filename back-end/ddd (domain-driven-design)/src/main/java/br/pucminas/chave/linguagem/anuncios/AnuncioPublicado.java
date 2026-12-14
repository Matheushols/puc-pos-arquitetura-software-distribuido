package br.pucminas.chave.linguagem.anuncios;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.comum.PessoaId;
import org.jmolecules.event.annotation.DomainEvent;

/** An ad is open for proposals, with the fields Locação needs (customer/supplier, section 8). */
@DomainEvent
public record AnuncioPublicado(AnuncioId anuncioId, PessoaId proprietario, Dinheiro valorPedido, Endereco endereco) {
}
