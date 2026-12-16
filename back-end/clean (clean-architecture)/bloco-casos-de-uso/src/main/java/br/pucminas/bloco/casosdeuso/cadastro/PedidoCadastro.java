package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.CondominioId;

import java.util.List;

/** RF01. {@code nome} and {@code cidade} create the condominium when it does not exist yet. */
public record PedidoCadastro(Solicitante solicitante, CondominioId condominio, String nome, String cidade,
                             List<NovaUnidade> unidades) {
}
