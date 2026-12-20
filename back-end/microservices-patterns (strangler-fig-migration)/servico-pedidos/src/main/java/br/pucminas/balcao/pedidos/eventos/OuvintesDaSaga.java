package br.pucminas.balcao.pedidos.eventos;

import br.pucminas.balcao.pedidos.aplicacao.Acompanhamento;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The events of the other services that change an order (section 11.2). */
@Component
public class OuvintesDaSaga {

    private final ObjectMapper json;
    private final Processados processados;
    private final Acompanhamento acompanhamento;

    public OuvintesDaSaga(ObjectMapper json, Processados processados, Acompanhamento acompanhamento) {
        this.json = json;
        this.processados = processados;
        this.acompanhamento = acompanhamento;
    }

    record PedidoEmSeparacao(Instant prazo) {
    }

    record ItemSemProduto(String sku) {
    }

    record PedidoRetirado(List<String> itensSemReceita) {
    }

    record PedidoCancelado(String motivo) {
    }

    record PagamentoCapturado(BigDecimal valor, boolean descontoPendente) {
    }

    record PagamentoEstornado(BigDecimal valor) {
    }

    @KafkaListener(topics = {"balcao.estoque", "balcao.pagamentos", "balcao.lojas"})
    public void receber(String mensagem) {
        Evento evento = Evento.ler(json, mensagem);
        processados.umaVez(evento.id(), () -> aplicar(evento));
    }

    private void aplicar(Evento evento) {
        UUID pedido = evento.pedidoId();
        switch (evento.tipo()) {
            case "EstoqueReservado" -> acompanhamento.avancar(pedido, StatusPedido.RESERVADO, null);
            case "EstoqueIndisponivel" -> acompanhamento.avancar(pedido, StatusPedido.CANCELADO,
                    "Pedido cancelado: a loja vendeu as últimas unidades. Nada foi cobrado.");
            case "PagamentoPreAutorizado" -> acompanhamento.avancar(pedido, StatusPedido.CONFIRMADO,
                    "Pedido confirmado. A loja já está separando.");
            case "PagamentoNaRetirada" -> acompanhamento.avancar(pedido, StatusPedido.AGUARDANDO_RECEITA,
                    "Pedido confirmado. Leve a receita: o pagamento é na loja, depois da conferência.");
            case "PagamentoRecusado" -> acompanhamento.avancar(pedido, StatusPedido.CANCELADO,
                    "Pedido cancelado: o pagamento não foi autorizado.");
            case "PedidoEmSeparacao" ->
                    acompanhamento.emSeparacao(pedido, evento.dadosComo(json, PedidoEmSeparacao.class).prazo());
            case "ItemSemProduto" ->
                    acompanhamento.itemSemProduto(pedido, evento.dadosComo(json, ItemSemProduto.class).sku());
            case "PedidoProntoParaRetirada" -> acompanhamento.avancar(pedido, StatusPedido.PRONTO,
                    "Seu pedido está pronto. Retire em até 3 dias com o código e um documento.");
            case "PedidoRetirado" ->
                    acompanhamento.retirado(pedido, evento.dadosComo(json, PedidoRetirado.class).itensSemReceita());
            case "PedidoExpirado" -> acompanhamento.avancar(pedido, StatusPedido.EXPIRADO,
                    "O prazo de 3 dias para retirar terminou. Nada foi cobrado.");
            case "PedidoCancelado" -> acompanhamento.avancar(pedido, StatusPedido.CANCELADO,
                    "Pedido cancelado: " + evento.dadosComo(json, PedidoCancelado.class).motivo() + ". Nada foi cobrado.");
            case "PagamentoCapturado" -> {
                PagamentoCapturado pago = evento.dadosComo(json, PagamentoCapturado.class);
                acompanhamento.pago(pedido, pago.valor(), pago.descontoPendente());
            }
            case "PagamentoEstornado" ->
                    acompanhamento.estornado(pedido, evento.dadosComo(json, PagamentoEstornado.class).valor());
            default -> { }   // events of the saga that do not change the order
        }
    }
}
