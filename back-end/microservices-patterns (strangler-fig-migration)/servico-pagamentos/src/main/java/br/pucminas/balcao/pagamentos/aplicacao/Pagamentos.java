package br.pucminas.balcao.pagamentos.aplicacao;

import br.pucminas.balcao.pagamentos.dominio.Pagamento;
import br.pucminas.balcao.pagamentos.dominio.RepositorioDePagamentos;
import br.pucminas.balcao.pagamentos.dominio.StatusPagamento;
import br.pucminas.balcao.pagamentos.eventos.Outbox;
import br.pucminas.balcao.pagamentos.eventos.Processados;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoCancelado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoCapturado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoEstornado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoNaRetirada;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoPreAutorizado;
import br.pucminas.balcao.pagamentos.eventos.Publicados.PagamentoRecusado;
import br.pucminas.balcao.pagamentos.externos.ConsultaDeDescontos;
import br.pucminas.balcao.pagamentos.externos.GatewayDePagamento;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * RF06. Each step calls the outside first and records afterwards, in a short transaction: calling inside it is what
 * froze the tills of the monolith (section 12.1). If the process dies in between, the event comes again and the
 * idempotency key of the gateway makes the repeated call harmless.
 */
@Service
public class Pagamentos {

    private final RepositorioDePagamentos pagamentos;
    private final Processados processados;
    private final Outbox outbox;
    private final GatewayDePagamento gateway;
    private final ConsultaDeDescontos descontos;

    public Pagamentos(RepositorioDePagamentos pagamentos, Processados processados, Outbox outbox,
                      GatewayDePagamento gateway, ConsultaDeDescontos descontos) {
        this.pagamentos = pagamentos;
        this.processados = processados;
        this.outbox = outbox;
        this.gateway = gateway;
        this.descontos = descontos;
    }

    public void pedidoCriado(UUID evento, Pagamento novo) {
        processados.umaVez(evento, () -> pagamentos.inserir(novo));
    }

    /** RN09, and RN03 for the orders paid at the store. */
    public void estoqueReservado(UUID evento, UUID pedidoId) {
        Pagamento pagamento = exigir(pedidoId);
        if (pagamento.status() != StatusPagamento.PENDENTE) {
            return;
        }
        if (pagamento.pagoNaRetirada()) {
            processados.umaVez(evento, () -> {
                pagamentos.mudarStatus(pedidoId, StatusPagamento.NA_RETIRADA);
                outbox.publicar(pedidoId, new PagamentoNaRetirada(pedidoId, pagamento.valor()));
            });
            return;
        }
        BigDecimal valor = pagamento.valor();
        Optional<String> transacao = gateway.preAutorizar(pedidoId, pagamento.cartao(), valor);
        processados.umaVez(evento, () -> transacao.ifPresentOrElse(
                id -> preAutorizado(pedidoId, id, valor), () -> recusado(pedidoId, valor)));
    }

    private void preAutorizado(UUID pedidoId, String transacao, BigDecimal valor) {
        pagamentos.autorizar(pedidoId, transacao, valor);
        pagamentos.registrar(pedidoId, "PRE_AUTORIZACAO", valor);
        outbox.publicar(pedidoId, new PagamentoPreAutorizado(pedidoId, valor));
    }

    private void recusado(UUID pedidoId, BigDecimal valor) {
        pagamentos.mudarStatus(pedidoId, StatusPagamento.RECUSADO);
        pagamentos.registrar(pedidoId, "RECUSA", valor);
        outbox.publicar(pedidoId, new PagamentoRecusado(pedidoId));
    }

    /** Section 11.4: the authorization shrinks to what the store found. */
    public void itemSemProduto(UUID evento, UUID pedidoId, String sku) {
        Pagamento pagamento = exigir(pedidoId);
        if (!pagamento.status().aberto() || !pagamento.skus().contains(sku)) {
            return;
        }
        Pagamento ajustado = pagamento.sem(List.of(sku));
        BigDecimal valor = ajustado.valor();
        // With nothing left, the store cancels the order and the authorization goes with it.
        if (!pagamento.pagoNaRetirada() && valor.signum() > 0) {
            gateway.ajustar(pedidoId, pagamento.transacaoExterna(), valor);
        }
        processados.umaVez(evento, () -> {
            pagamentos.salvarItens(ajustado);
            if (!pagamento.pagoNaRetirada()) {
                pagamentos.ajustarAutorizado(pedidoId, valor);
            }
            pagamentos.registrar(pedidoId, "AJUSTE", valor);
        });
    }

    public record Retirada(List<String> skus, String comprovante) {
    }

    /** Section 18.6: the pending discount is asked again before the capture. */
    public void pedidoRetirado(UUID evento, UUID pedidoId, Retirada retirada) {
        Pagamento pagamento = exigir(pedidoId);
        if (!pagamento.status().aberto()) {
            return;
        }
        Pagamento fechado = comDescontoPendente(pagamento.somenteCom(retirada.skus()));
        BigDecimal valor = fechado.valor();
        if (!pagamento.pagoNaRetirada()) {
            gateway.capturar(pedidoId, pagamento.transacaoExterna(), valor);
        }
        processados.umaVez(evento, () -> {
            pagamentos.salvarItens(fechado);
            pagamentos.capturar(pedidoId, valor);
            pagamentos.registrar(pedidoId, pagamento.pagoNaRetirada() ? "PAGO_NA_LOJA" : "CAPTURA", valor);
            BigDecimal liberado = pagamento.autorizado().subtract(valor).max(BigDecimal.ZERO);
            outbox.publicar(pedidoId, new PagamentoCapturado(pedidoId, valor, liberado, fechado.descontoPendente(),
                    retirada.comprovante()));
        });
    }

    /** Expired or cancelled. A payment still being authorized is not here: the store only closes what it received. */
    public void cancelar(UUID evento, UUID pedidoId) {
        Pagamento pagamento = exigir(pedidoId);
        if (!pagamento.status().aberto()) {
            return;
        }
        if (!pagamento.pagoNaRetirada()) {
            gateway.cancelar(pedidoId, pagamento.transacaoExterna());
        }
        processados.umaVez(evento, () -> {
            pagamentos.mudarStatus(pedidoId, StatusPagamento.CANCELADO);
            pagamentos.registrar(pedidoId, "CANCELAMENTO", pagamento.autorizado());
            outbox.publicar(pedidoId, new PagamentoCancelado(pedidoId, pagamento.autorizado()));
        });
    }

    /** What was paid at the till is also given back there, so only the card payments call the gateway. */
    public void devolvido(UUID evento, UUID pedidoId) {
        Pagamento pagamento = exigir(pedidoId);
        if (pagamento.status() != StatusPagamento.CAPTURADO) {
            return;
        }
        if (!pagamento.pagoNaRetirada()) {
            gateway.estornar(pedidoId, pagamento.transacaoExterna(), pagamento.capturado());
        }
        processados.umaVez(evento, () -> {
            pagamentos.mudarStatus(pedidoId, StatusPagamento.ESTORNADO);
            pagamentos.registrar(pedidoId, "ESTORNO", pagamento.capturado());
            outbox.publicar(pedidoId, new PagamentoEstornado(pedidoId, pagamento.capturado()));
        });
    }

    public record Previa(BigDecimal valor, boolean descontoPendente) {
    }

    /**
     * What will be charged at the counter, so the customer hears it before paying (RN12). A discount obtained here is
     * kept: the value the customer heard is the value captured.
     */
    public Optional<Previa> previa(UUID pedidoId, Collection<String> semReceita) {
        return pagamentos.buscar(pedidoId).filter(pagamento -> pagamento.status().aberto()).map(pagamento -> {
            Pagamento atual = comDescontoPendente(pagamento);
            if (pagamento.descontoPendente() && !atual.descontoPendente()) {
                pagamentos.salvarItens(atual);
            }
            return new Previa(atual.sem(semReceita).valor(), atual.descontoPendente());
        });
    }

    private Pagamento comDescontoPendente(Pagamento pagamento) {
        if (!pagamento.descontoPendente() || pagamento.itens().isEmpty()) {
            return pagamento;
        }
        return descontos.consultar(pagamento.clienteRef(), pagamento.skus()).map(pagamento::comDescontos).orElse(pagamento);
    }

    /** {@code PedidoCriado} comes from another topic and may be a moment behind: the consumer tries again. */
    private Pagamento exigir(UUID pedidoId) {
        return pagamentos.buscar(pedidoId)
                .orElseThrow(() -> new IllegalStateException("Pedido " + pedidoId + " ainda não chegou."));
    }
}
