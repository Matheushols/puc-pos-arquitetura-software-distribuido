package br.pucminas.rango.presentation.mapper;

import br.pucminas.rango.business.CotacaoPedido;
import br.pucminas.rango.business.comando.ItemSolicitado;
import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.model.Avaliacao;
import br.pucminas.rango.model.HistoricoStatus;
import br.pucminas.rango.model.ItemPedido;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.ValoresPedido;
import br.pucminas.rango.presentation.dto.AvaliacaoResponse;
import br.pucminas.rango.presentation.dto.CotacaoResponse;
import br.pucminas.rango.presentation.dto.CriarPedidoRequest;
import br.pucminas.rango.presentation.dto.HistoricoStatusResponse;
import br.pucminas.rango.presentation.dto.PedidoResponse;
import br.pucminas.rango.presentation.dto.PedidoResumoResponse;
import br.pucminas.rango.presentation.dto.RestauranteRefResponse;

public final class PedidoMapper {

    private PedidoMapper() {
    }

    public static SolicitacaoPedido paraComando(CriarPedidoRequest request) {
        return new SolicitacaoPedido(request.clienteId(), request.restauranteId(), request.enderecoId(),
                request.itens().stream()
                        .map(item -> new ItemSolicitado(item.itemId(), item.quantidade(), item.observacao()))
                        .toList(),
                request.cupom(), request.pagamento().forma(), request.pagamento().trocoPara());
    }

    public static CotacaoResponse paraResponse(CotacaoPedido cotacaoPedido) {
        Cotacao valores = cotacaoPedido.valores();
        return new CotacaoResponse(valores.subtotal(), valores.taxaEntrega(), valores.desconto(), valores.total(),
                cotacaoPedido.distanciaKm(), cotacaoPedido.restauranteAberto(), cotacaoPedido.avisos());
    }

    public static PedidoResponse paraResponse(Pedido pedido) {
        ValoresPedido valores = pedido.getValores();
        return new PedidoResponse(pedido.getId(), pedido.getStatus(), referencia(pedido.getRestaurante()),
                pedido.getEnderecoEntrega(), pedido.getDistanciaKm(),
                pedido.getItens().stream().map(PedidoMapper::paraResponse).toList(),
                new PedidoResponse.Valores(valores.getSubtotal(), valores.getTaxaEntrega(), valores.getDesconto(),
                        valores.getTotal()),
                pedido.getCupomCodigo(),
                new PedidoResponse.Pagamento(pedido.getPagamento().getForma(), pedido.getPagamento().getTrocoPara(),
                        pedido.troco()),
                pedido.getMotivoCancelamento(), pedido.getCriadoEm(), pedido.getEntregueEm(),
                pedido.getHistorico().stream().map(PedidoMapper::paraResponse).toList());
    }

    public static PedidoResumoResponse paraResumo(Pedido pedido) {
        return new PedidoResumoResponse(pedido.getId(), pedido.getStatus(), referencia(pedido.getRestaurante()),
                pedido.getValores().getTotal(), pedido.getCriadoEm());
    }

    public static AvaliacaoResponse paraResponse(Avaliacao avaliacao) {
        return new AvaliacaoResponse(avaliacao.getId(), avaliacao.getPedido().getId(), avaliacao.getNota(),
                avaliacao.getComentario(), avaliacao.getCriadaEm());
    }

    private static PedidoResponse.Item paraResponse(ItemPedido item) {
        return new PedidoResponse.Item(item.getItemCardapioId(), item.getNome(), item.getPrecoUnitario(),
                item.getQuantidade(), item.getObservacao(), item.totalItem());
    }

    private static HistoricoStatusResponse paraResponse(HistoricoStatus historico) {
        return new HistoricoStatusResponse(historico.getStatusAnterior(), historico.getStatusNovo(),
                historico.getAtor(), historico.getOcorridoEm());
    }

    private static RestauranteRefResponse referencia(Restaurante restaurante) {
        return new RestauranteRefResponse(restaurante.getId(), restaurante.getNome());
    }
}
