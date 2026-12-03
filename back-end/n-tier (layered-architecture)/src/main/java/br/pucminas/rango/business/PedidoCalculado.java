package br.pucminas.rango.business;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Everything a quote or a new order needs, computed once by {@link CotadorPedido}. */
record PedidoCalculado(
        Cliente cliente,
        Restaurante restaurante,
        Endereco endereco,
        List<ItemCalculado> itens,
        BigDecimal distanciaKm,
        boolean restauranteAberto,
        Optional<Cupom> cupomAplicado,
        Cotacao cotacao,
        List<RegraNegocioException> violacoes) {

    record ItemCalculado(ItemCardapio item, int quantidade, String observacao) {
    }

    Optional<RegraNegocioException> primeiraViolacao() {
        return violacoes.stream().findFirst();
    }

    List<String> avisos() {
        return violacoes.stream().map(RegraNegocioException::getMessage).toList();
    }
}
