package br.pucminas.balcao.lojas.separacao;

/** Also the answer for an order of another store (API1, section 20). */
public class PedidoNaoEncontradoException extends RuntimeException {

    public PedidoNaoEncontradoException() {
        super("Pedido não encontrado nesta loja.");
    }
}
