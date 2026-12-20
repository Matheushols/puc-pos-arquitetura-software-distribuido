package br.pucminas.balcao.estoque.eventos;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import br.pucminas.balcao.estoque.comandos.Reservas;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Instant;
import java.util.List;

import static br.pucminas.balcao.estoque.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.estoque.eventos.EventosDeContrato.evento;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Section 13.5: the fields of the events of the others that Estoque reads. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ContratosDosEventosConsumidosTest {

    private final Reservas reservas = mock(Reservas.class);
    private final OuvintesDaSaga saga = new OuvintesDaSaga(EventosDeContrato.JSON, EventosDeContrato.processados(), reservas);

    @Pact(provider = "pedidos-eventos", consumer = "estoque")
    MessagePact dePedidos(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("um pedido criado").withContent(evento("PedidoCriado", dados -> {
            dados.integerType("lojaId", 12);
            dados.minArrayLike("itens", 1, item -> {
                item.stringType("sku", "7891000100103");
                item.integerType("quantidade", 1);
            });
        })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "dePedidos")
    void pedidos(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(reservas).reservar(PEDIDO, 12, List.of(new Reservas.Item("7891000100103", 1)));
    }

    @Pact(provider = "lojas-eventos", consumer = "estoque")
    MessagePact deLojas(MessagePactBuilder pacto) {
        return pacto
                .expectsToReceive("um item sem produto").withContent(evento("ItemSemProduto", dados ->
                        dados.stringType("sku", "7891000100202")))
                .expectsToReceive("um pedido pronto").withContent(evento("PedidoProntoParaRetirada", dados ->
                        dados.stringMatcher("prontoEm", EventosDeContrato.INSTANTE, "2027-03-15T13:31:00Z")))
                .expectsToReceive("um pedido retirado").withContent(evento("PedidoRetirado", dados ->
                        dados.minArrayLike("itensRetirados", 1, item -> {
                            item.stringType("sku", "7891000100103");
                            item.integerType("quantidade", 1);
                        })))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deLojas")
    void lojas(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(reservas).liberar(PEDIDO, List.of("7891000100202"));
        verify(reservas).pedidoPronto(PEDIDO, Instant.parse("2027-03-15T13:31:00Z"));
        verify(reservas).baixar(PEDIDO, List.of("7891000100103"));
    }
}
