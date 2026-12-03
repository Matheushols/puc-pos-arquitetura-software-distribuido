package br.pucminas.rango.business.excecao;

import br.pucminas.rango.model.StatusPedido;

public class TransicaoInvalidaException extends RuntimeException {

    public TransicaoInvalidaException(Long pedidoId, StatusPedido statusAtual, String acaoNoParticipio) {
        super("Pedido %d está em %s e não pode ser %s.".formatted(pedidoId, statusAtual, acaoNoParticipio));
    }
}
