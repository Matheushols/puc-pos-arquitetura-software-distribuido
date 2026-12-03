package br.pucminas.rango.business;

import br.pucminas.rango.business.PedidoCalculado.ItemCalculado;
import br.pucminas.rango.business.comando.ItemSolicitado;
import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.business.excecao.ForaDoRaioException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RestauranteFechadoException;
import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.business.regras.Coordenada;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.business.regras.PoliticaCupom;
import br.pucminas.rango.business.regras.ValidadorPedido;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.CondicoesEntrega;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Localizacao;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.persistence.ClienteRepository;
import br.pucminas.rango.persistence.CupomRepository;
import br.pucminas.rango.persistence.EnderecoRepository;
import br.pucminas.rango.persistence.ItemCardapioRepository;
import br.pucminas.rango.persistence.UsoCupomRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loads what an order refers to and applies the pricing rules in the order of the specification:
 * opening hours, delivery radius, subtotal and minimum order, fee, coupon, total and cash change.
 * Problems with the request itself (unknown ids, invalid items) are thrown right away; rule
 * violations are collected so the quote can report them and order creation can reject them.
 */
@Component
public class CotadorPedido {

    private final ClienteRepository clientes;
    private final EnderecoRepository enderecos;
    private final ItemCardapioRepository itensCardapio;
    private final CupomRepository cupons;
    private final UsoCupomRepository usosCupom;
    private final RestauranteService restaurantes;
    private final CalculadoraEntrega calculadora;
    private final PoliticaCupom politicaCupom;
    private final ValidadorPedido validador;
    private final Clock relogio;

    public CotadorPedido(ClienteRepository clientes, EnderecoRepository enderecos,
                         ItemCardapioRepository itensCardapio, CupomRepository cupons,
                         UsoCupomRepository usosCupom, RestauranteService restaurantes,
                         CalculadoraEntrega calculadora, PoliticaCupom politicaCupom,
                         ValidadorPedido validador, Clock relogio) {
        this.clientes = clientes;
        this.enderecos = enderecos;
        this.itensCardapio = itensCardapio;
        this.cupons = cupons;
        this.usosCupom = usosCupom;
        this.restaurantes = restaurantes;
        this.calculadora = calculadora;
        this.politicaCupom = politicaCupom;
        this.validador = validador;
        this.relogio = relogio;
    }

    PedidoCalculado calcular(SolicitacaoPedido solicitacao) {
        Cliente cliente = clientes.findById(solicitacao.clienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente", solicitacao.clienteId()));
        Restaurante restaurante = restaurantes.buscar(solicitacao.restauranteId());
        Endereco endereco = enderecos.findByIdAndClienteId(solicitacao.enderecoId(), cliente.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Endereço", solicitacao.enderecoId()));
        List<ItemCalculado> itens = resolverItens(solicitacao.itens(), restaurante);

        Violacoes violacoes = new Violacoes();
        boolean aberto = restaurantes.estaAberto(restaurante);
        if (!aberto) {
            violacoes.registrar(new RestauranteFechadoException(restaurante.getNome()));
        }
        CondicoesEntrega condicoes = restaurante.getCondicoesEntrega();
        double distancia = calculadora.distanciaKm(coordenada(restaurante.getLocalizacao()),
                coordenada(endereco.getLocalizacao()));
        BigDecimal distanciaArredondada = CalculadoraEntrega.arredondar(distancia);
        if (!calculadora.atende(distancia, condicoes.getRaioEntregaKm())) {
            violacoes.registrar(new ForaDoRaioException(restaurante.getNome(), condicoes.getRaioEntregaKm(),
                    distanciaArredondada));
        }
        BigDecimal subtotal = subtotal(itens);
        violacoes.verificar(() -> validador.validarPedidoMinimo(subtotal, condicoes.getPedidoMinimo()));
        BigDecimal taxa = calculadora.taxa(distancia, condicoes.getTaxaBase(), condicoes.getValorPorKm());

        Optional<Cupom> cupom = cupomAplicavel(solicitacao.cupom(), cliente, subtotal, violacoes);
        BigDecimal desconto = cupom.map(c -> politicaCupom.desconto(c, subtotal, taxa)).orElse(zero());
        Cotacao cotacao = Cotacao.calcular(subtotal, taxa, desconto);
        violacoes.verificar(() -> validador.validarTroco(solicitacao.formaPagamento(), solicitacao.trocoPara(),
                cotacao.total()));

        return new PedidoCalculado(cliente, restaurante, endereco, itens, distanciaArredondada, aberto, cupom,
                cotacao, violacoes.todas());
    }

    private List<ItemCalculado> resolverItens(List<ItemSolicitado> solicitados, Restaurante restaurante) {
        validador.validarQuantidadeDeItens(solicitados.size());
        Map<Long, ItemCardapio> porId = itensCardapio.findAllById(solicitados.stream().map(ItemSolicitado::itemId).toList())
                .stream().collect(Collectors.toMap(ItemCardapio::getId, Function.identity()));
        return solicitados.stream().map(solicitado -> {
            ItemCardapio item = Optional.ofNullable(porId.get(solicitado.itemId()))
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Item", solicitado.itemId()));
            validador.validarItem(item, restaurante, solicitado.quantidade(), solicitado.observacao());
            return new ItemCalculado(item, solicitado.quantidade(), solicitado.observacao());
        }).toList();
    }

    private Optional<Cupom> cupomAplicavel(String codigo, Cliente cliente, BigDecimal subtotal, Violacoes violacoes) {
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        String normalizado = CupomService.normalizar(codigo);
        Optional<Cupom> cupom = cupons.findByCodigo(normalizado);
        if (cupom.isEmpty()) {
            violacoes.registrar(new CupomInvalidoException(normalizado, "não existe"));
            return Optional.empty();
        }
        boolean jaUsou = usosCupom.existsByCupomIdAndClienteId(cupom.get().getId(), cliente.getId());
        boolean valido = violacoes.verificar(() -> politicaCupom.validar(cupom.get(), subtotal, jaUsou, relogio.instant()));
        return valido ? cupom : Optional.empty();
    }

    private static BigDecimal subtotal(List<ItemCalculado> itens) {
        return itens.stream()
                .map(i -> i.item().getPreco().multiply(BigDecimal.valueOf(i.quantidade())))
                .reduce(zero(), BigDecimal::add);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static Coordenada coordenada(Localizacao localizacao) {
        return Coordenada.de(localizacao.getLatitude(), localizacao.getLongitude());
    }
}
