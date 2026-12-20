package br.pucminas.balcao.pagamentos.eventos;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import br.pucminas.balcao.pagamentos.aplicacao.Pagamentos;
import br.pucminas.balcao.pagamentos.dominio.Pagamento;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;

import static br.pucminas.balcao.pagamentos.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.pagamentos.eventos.EventosDeContrato.evento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Section 13.5: the fields of the events of the others that Pagamentos reads. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ContratosDosEventosConsumidosTest {

    private final Pagamentos pagamentos = mock(Pagamentos.class);
    private final OuvintesDaSaga saga =
            new OuvintesDaSaga(EventosDeContrato.JSON, EventosDeContrato.processados(), pagamentos);

    @Pact(provider = "pedidos-eventos", consumer = "pagamentos")
    MessagePact dePedidos(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("um pedido criado").withContent(evento("PedidoCriado", dados -> {
            dados.stringType("cartao", "tok_ok");
            dados.stringType("clienteRef", "referencia-cifrada");
            dados.booleanType("descontoPendente", true);
            dados.booleanType("pagoNaRetirada", false);
            dados.minArrayLike("itens", 1, item -> {
                item.stringType("sku", "7891000100103");
                item.integerType("quantidade", 1);
                item.numberType("precoUnitario", new BigDecimal("89.9"));
                item.numberType("desconto", new BigDecimal("31.46"));
            });
        })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "dePedidos")
    void pedidos(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        ArgumentCaptor<Pagamento> novo = ArgumentCaptor.forClass(Pagamento.class);
        verify(pagamentos).pedidoCriado(any(), novo.capture());
        assertThat(novo.getValue().valor()).isEqualByComparingTo("58.44");
        assertThat(novo.getValue().clienteRef()).isEqualTo("referencia-cifrada");
    }

    @Pact(provider = "estoque-eventos", consumer = "pagamentos")
    MessagePact deEstoque(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("um estoque reservado").withContent(evento("EstoqueReservado", dados -> { })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deEstoque")
    void estoque(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(pagamentos).estoqueReservado(any(), eq(PEDIDO));
    }

    @Pact(provider = "lojas-eventos", consumer = "pagamentos")
    MessagePact deLojas(MessagePactBuilder pacto) {
        return pacto
                .expectsToReceive("um item sem produto").withContent(evento("ItemSemProduto", dados ->
                        dados.stringType("sku", "7891000100202")))
                .expectsToReceive("um pedido retirado").withContent(evento("PedidoRetirado", dados ->
                        dados.minArrayLike("itensRetirados", 1, item -> item.stringType("sku", "7891000100103"))))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deLojas")
    void lojas(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(pagamentos).itemSemProduto(any(), eq(PEDIDO), eq("7891000100202"));
        verify(pagamentos).pedidoRetirado(any(), eq(PEDIDO),
                eq(new Pagamentos.Retirada(List.of("7891000100103"), null)));
    }
}
