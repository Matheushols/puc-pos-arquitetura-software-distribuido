package br.pucminas.rango.presentation.mapper;

import br.pucminas.rango.business.RestauranteProximo;
import br.pucminas.rango.business.SecaoCardapio;
import br.pucminas.rango.business.comando.NovoItemCardapio;
import br.pucminas.rango.business.comando.NovoRestaurante;
import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.model.CondicoesEntrega;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.presentation.dto.CardapioResponse;
import br.pucminas.rango.presentation.dto.ItemCardapioRequest;
import br.pucminas.rango.presentation.dto.ItemCardapioResponse;
import br.pucminas.rango.presentation.dto.RestauranteRequest;
import br.pucminas.rango.presentation.dto.RestauranteResponse;
import br.pucminas.rango.presentation.dto.RestauranteResumoResponse;

import java.util.List;

public final class RestauranteMapper {

    private RestauranteMapper() {
    }

    public static NovoRestaurante paraComando(RestauranteRequest request) {
        return new NovoRestaurante(request.nome().strip(), request.cnpj(), request.categoria(), request.latitude(),
                request.longitude(), request.raioEntregaKm(), request.pedidoMinimo(), request.taxaBase(),
                request.valorPorKm(), request.abertura(), request.fechamento());
    }

    public static NovoItemCardapio paraComando(ItemCardapioRequest request) {
        return new NovoItemCardapio(request.nome().strip(), request.descricao(), request.categoria().strip(),
                request.preco());
    }

    public static RestauranteResponse paraResponse(Restaurante restaurante, boolean aberto) {
        CondicoesEntrega condicoes = restaurante.getCondicoesEntrega();
        return new RestauranteResponse(restaurante.getId(), restaurante.getNome(), restaurante.getCnpj(),
                restaurante.getCategoria(), restaurante.getLocalizacao().getLatitude(),
                restaurante.getLocalizacao().getLongitude(), condicoes.getRaioEntregaKm(), condicoes.getPedidoMinimo(),
                condicoes.getTaxaBase(), condicoes.getValorPorKm(), restaurante.getHorario().getAbertura(),
                restaurante.getHorario().getFechamento(), restaurante.isPausado(), aberto,
                restaurante.getNotaMedia(), restaurante.getTotalAvaliacoes());
    }

    public static RestauranteResumoResponse paraResumo(RestauranteProximo proximo) {
        Restaurante restaurante = proximo.restaurante();
        return new RestauranteResumoResponse(restaurante.getId(), restaurante.getNome(), restaurante.getCategoria(),
                CalculadoraEntrega.arredondar(proximo.distanciaKm()), proximo.taxaEntrega(), proximo.aberto(),
                restaurante.getNotaMedia());
    }

    public static ItemCardapioResponse paraResponse(ItemCardapio item) {
        return new ItemCardapioResponse(item.getId(), item.getNome(), item.getDescricao(), item.getCategoria(),
                item.getPreco(), item.isDisponivel());
    }

    public static CardapioResponse paraCardapio(Long restauranteId, List<SecaoCardapio> secoes) {
        return new CardapioResponse(restauranteId, secoes.stream()
                .map(secao -> new CardapioResponse.Secao(secao.categoria(),
                        secao.itens().stream().map(RestauranteMapper::paraResponse).toList()))
                .toList());
    }
}
