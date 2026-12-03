package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.regras.AcaoPedido;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido.Transicao;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class PedidoService {

    private static final Logger LOG = LoggerFactory.getLogger(PedidoService.class);

    static final String MOTIVO_EXPIRACAO = "Restaurante não confirmou a tempo";

    private final CotadorPedido cotador;
    private final PedidoRepository pedidos;
    private final UsoCupomRepository usosCupom;
    private final ClienteService clientes;
    private final RestauranteService restaurantes;
    private final MaquinaEstadosPedido maquina;
    private final Clock relogio;

    public PedidoService(CotadorPedido cotador, PedidoRepository pedidos, UsoCupomRepository usosCupom,
                         ClienteService clientes, RestauranteService restaurantes,
                         MaquinaEstadosPedido maquina, Clock relogio) {
        this.cotador = cotador;
        this.pedidos = pedidos;
        this.usosCupom = usosCupom;
        this.clientes = clientes;
        this.restaurantes = restaurantes;
        this.maquina = maquina;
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

    /** RF11: the order with its items and status history. */
    @Transactional(readOnly = true)
    public Pedido buscar(Long id) {
        return pedidos.findComDetalhesById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Pedido", id));
    }

    /** RF12: the customer's orders, newest first. */
    @Transactional(readOnly = true)
    public Page<Pedido> listarDoCliente(Long clienteId, Pageable pagina) {
        clientes.buscar(clienteId);
        return pedidos.findByClienteIdOrderByCriadoEmDesc(clienteId, pagina);
    }

    /** RF13: the restaurant queue, oldest first, optionally filtered by status. */
    @Transactional(readOnly = true)
    public Page<Pedido> filaDoRestaurante(Long restauranteId, StatusPedido status, Pageable pagina) {
        restaurantes.buscar(restauranteId);
        return pedidos.buscarFila(restauranteId, status, pagina);
    }

    /** RF14: confirm, start preparing, dispatch or deliver. */
    @Transactional
    public Pedido avancar(Long id, AcaoPedido acao) {
        return transicionar(buscar(id), acao, null);
    }

    /** RF15: cancellation by the customer. */
    @Transactional
    public Pedido cancelar(Long id, String motivo) {
        return transicionar(buscar(id), AcaoPedido.CANCELAR, motivo);
    }

    /** RF15: refusal by the restaurant. */
    @Transactional
    public Pedido recusar(Long id, String motivo) {
        return transicionar(buscar(id), AcaoPedido.RECUSAR, motivo);
    }

    /** RF18: cancellation by the system when the restaurant did not confirm in time. */
    @Transactional
    public Pedido expirar(Long id) {
        return transicionar(buscar(id), AcaoPedido.EXPIRAR, MOTIVO_EXPIRACAO);
    }

    private Pedido transicionar(Pedido pedido, AcaoPedido acao, String motivo) {
        StatusPedido anterior = pedido.getStatus();
        Transicao transicao = maquina.validar(pedido.getId(), anterior, acao);
        Instant agora = relogio.instant();
        if (transicao.destino() == StatusPedido.CANCELADO) {
            maquina.validarMotivo(motivo);
            pedido.cancelar(motivo.strip(), transicao.ator(), agora);
            devolverCupom(pedido);
        } else {
            pedido.mudarStatus(transicao.destino(), transicao.ator(), agora);
        }
        LOG.info("Pedido {} mudou de {} para {} por {}", pedido.getId(), anterior, transicao.destino(), transicao.ator());
        return pedido;
    }

    /** RN13: a cancelled order gives its coupon use back. */
    private void devolverCupom(Pedido pedido) {
        if (!pedido.temCupom()) {
            return;
        }
        usosCupom.findByPedidoId(pedido.getId()).ifPresent(uso -> {
            uso.getCupom().devolverUso();
            usosCupom.delete(uso);
        });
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
