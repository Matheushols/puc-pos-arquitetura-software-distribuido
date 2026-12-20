package br.pucminas.balcao.pedidos.eventos;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonRootValue;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import br.pucminas.balcao.pedidos.aplicacao.Acompanhamento;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static br.pucminas.balcao.pedidos.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.pedidos.eventos.EventosDeContrato.evento;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Section 13.5: the fields of the events of the others that Pedidos reads. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ContratosDosEventosConsumidosTest {

    private final Acompanhamento acompanhamento = mock(Acompanhamento.class);
    private final OuvintesDaSaga saga =
            new OuvintesDaSaga(EventosDeContrato.JSON, EventosDeContrato.processados(), acompanhamento);

    @Pact(provider = "estoque-eventos", consumer = "pedidos")
    MessagePact deEstoque(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("um estoque reservado").withContent(evento("EstoqueReservado", dados -> { })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deEstoque")
    void estoque(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(acompanhamento).avancar(PEDIDO, StatusPedido.RESERVADO, null);
    }

    @Pact(provider = "pagamentos-eventos", consumer = "pedidos")
    MessagePact dePagamentos(MessagePactBuilder pacto) {
        return pacto
                .expectsToReceive("um pagamento pré-autorizado").withContent(evento("PagamentoPreAutorizado", dados -> { }))
                .expectsToReceive("um pagamento capturado").withContent(evento("PagamentoCapturado", dados -> {
                    dados.numberType("valor", new BigDecimal("108.34"));
                    dados.booleanType("descontoPendente", false);
                }))
                .expectsToReceive("um pagamento estornado").withContent(evento("PagamentoEstornado", dados ->
                        dados.numberType("valor", new BigDecimal("108.34"))))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "dePagamentos")
    void pagamentos(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(acompanhamento).avancar(eq(PEDIDO), eq(StatusPedido.CONFIRMADO), any());
        verify(acompanhamento).pago(PEDIDO, new BigDecimal("108.34"), false);
        verify(acompanhamento).estornado(PEDIDO, new BigDecimal("108.34"));
    }

    @Pact(provider = "lojas-eventos", consumer = "pedidos")
    MessagePact deLojas(MessagePactBuilder pacto) {
        return pacto
                .expectsToReceive("um pedido em separação").withContent(evento("PedidoEmSeparacao", dados ->
                        dados.stringMatcher("prazo", EventosDeContrato.INSTANTE, "2027-03-15T14:03:14Z")))
                .expectsToReceive("um item sem produto").withContent(evento("ItemSemProduto", dados ->
                        dados.stringType("sku", "7891000100202")))
                .expectsToReceive("um pedido retirado").withContent(evento("PedidoRetirado", dados ->
                        dados.minArrayLike("itensSemReceita", 0, PactDslJsonRootValue.stringType("7891000100103"), 1)))
                .expectsToReceive("um pedido cancelado").withContent(evento("PedidoCancelado", dados ->
                        dados.stringType("motivo", "a seu pedido")))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deLojas")
    void lojas(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(acompanhamento).emSeparacao(PEDIDO, Instant.parse("2027-03-15T14:03:14Z"));
        verify(acompanhamento).itemSemProduto(PEDIDO, "7891000100202");
        verify(acompanhamento).retirado(eq(PEDIDO), any());
        verify(acompanhamento).avancar(eq(PEDIDO), eq(StatusPedido.CANCELADO), contains("a seu pedido"));
    }
}
