package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.PagamentoPedido;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.model.UsoCupom;
import br.pucminas.rango.model.ValoresPedido;
import br.pucminas.rango.persistence.PedidoRepository;
import br.pucminas.rango.persistence.UsoCupomRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class PedidoService {

    private static final Logger LOG = LoggerFactory.getLogger(PedidoService.class);

    private final CotadorPedido cotador;
    private final PedidoRepository pedidos;
    private final UsoCupomRepository usosCupom;
    private final Clock relogio;

    public PedidoService(CotadorPedido cotador, PedidoRepository pedidos, UsoCupomRepository usosCupom, Clock relogio) {
        this.cotador = cotador;
        this.pedidos = pedidos;
        this.usosCupom = usosCupom;
        this.relogio = relogio;
    }

    /** RF09: computes the values without saving anything. */
    @Transactional(readOnly = true)
    public CotacaoPedido cotar(SolicitacaoPedido solicitacao) {
        PedidoCalculado calculado = cotador.calcular(solicitacao);
        return new CotacaoPedido(calculado.cotacao(), calculado.distanciaKm(), calculado.restauranteAberto(),
                calculado.avisos());
    }

    /** RF10: creates the order, freezing names and prices (RN05) and registering the coupon use. */
    @Transactional
    public Pedido criar(SolicitacaoPedido solicitacao) {
        PedidoCalculado calculado = cotador.calcular(solicitacao);
        calculado.primeiraViolacao().ifPresent(violacao -> {
            throw violacao;
        });
        Instant agora = relogio.instant();
        Pedido pedido = novoPedido(solicitacao, calculado, agora);
        calculado.itens().forEach(i -> pedido.adicionarItem(i.item().getId(), i.item().getNome(),
                i.item().getPreco(), i.quantidade(), i.observacao()));
        pedido.mudarStatus(StatusPedido.CRIADO, AtorStatus.CLIENTE, agora);
        pedidos.save(pedido);
        calculado.cupomAplicado().ifPresent(cupom -> {
            cupom.registrarUso();
            usosCupom.save(new UsoCupom(cupom, calculado.cliente(), pedido));
        });
        LOG.info("Pedido {} criado no restaurante {}", pedido.getId(), calculado.restaurante().getId());
        return pedido;
    }

    private static Pedido novoPedido(SolicitacaoPedido solicitacao, PedidoCalculado calculado, Instant agora) {
        Cotacao cotacao = calculado.cotacao();
        ValoresPedido valores = new ValoresPedido(cotacao.subtotal(), cotacao.taxaEntrega(), cotacao.desconto(),
                cotacao.total());
        FormaPagamento forma = solicitacao.formaPagamento();
        PagamentoPedido pagamento = new PagamentoPedido(forma,
                forma == FormaPagamento.DINHEIRO ? solicitacao.trocoPara() : null);
        String cupom = calculado.cupomAplicado().map(Cupom::getCodigo).orElse(null);
        return new Pedido(calculado.cliente(), calculado.restaurante(), calculado.endereco().descricaoCompleta(),
                calculado.distanciaKm(), valores, cupom, pagamento, agora);
    }
}
