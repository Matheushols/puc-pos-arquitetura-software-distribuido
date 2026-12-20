package br.pucminas.balcao.lojas.eventos;

import au.com.dius.pact.consumer.MessagePactBuilder;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.consumer.junit5.ProviderType;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.annotations.Pact;
import au.com.dius.pact.core.model.messaging.Message;
import au.com.dius.pact.core.model.messaging.MessagePact;
import br.pucminas.balcao.lojas.separacao.FilaDeSeparacao;
import br.pucminas.balcao.lojas.separacao.Separacao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static br.pucminas.balcao.lojas.eventos.EventosDeContrato.PEDIDO;
import static br.pucminas.balcao.lojas.eventos.EventosDeContrato.evento;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Section 13.5: the fields of the events of the others that Lojas reads. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerType = ProviderType.ASYNCH, pactVersion = PactSpecVersion.V3)
class ContratosDosEventosConsumidosTest {

    private final FilaDeSeparacao fila = mock(FilaDeSeparacao.class);
    private final OuvintesDaSaga saga = new OuvintesDaSaga(EventosDeContrato.JSON, EventosDeContrato.processados(), fila);

    @Pact(provider = "pedidos-eventos", consumer = "lojas")
    MessagePact dePedidos(MessagePactBuilder pacto) {
        return pacto
                .expectsToReceive("um pedido criado").withContent(evento("PedidoCriado", dados -> {
                    dados.stringMatcher("codigoRetirada", "[A-Z]\\d[A-Z]-\\d\\d", "K7M-42");
                    dados.integerType("lojaId", 12);
                    dados.stringType("clienteNome", "Juliana Nogueira");
                    dados.stringType("autorizado", "João Nogueira");
                    dados.booleanType("descontoPendente", true);
                    dados.booleanType("pagoNaRetirada", false);
                    dados.minArrayLike("itens", 1, item -> {
                        item.stringType("sku", "7891000100103");
                        item.stringType("nome", "Arteris 50 mg");
                        item.integerType("quantidade", 1);
                        item.stringMatcher("classe", "LIVRE|RECEITA_SIMPLES|ANTIMICROBIANO", "RECEITA_SIMPLES");
                    });
                }))
                .expectsToReceive("um cancelamento solicitado").withContent(evento("CancelamentoSolicitado", dados -> { }))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "dePedidos")
    void pedidos(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        ArgumentCaptor<Separacao> nova = ArgumentCaptor.forClass(Separacao.class);
        verify(fila).pedidoCriado(nova.capture());
        assertThat(nova.getValue().codigoRetirada()).isEqualTo("K7M-42");
        assertThat(nova.getValue().itens()).singleElement().satisfies(item -> assertThat(item.exigeReceita()).isTrue());
        verify(fila).cancelamentoSolicitado(PEDIDO);
    }

    @Pact(provider = "pagamentos-eventos", consumer = "lojas")
    MessagePact dePagamentos(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("um pagamento pré-autorizado")
                .withContent(evento("PagamentoPreAutorizado", dados -> { })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "dePagamentos")
    void pagamentos(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(fila).pagamentoResolvido(eq(PEDIDO), any());
    }

    @Pact(provider = "estoque-eventos", consumer = "lojas")
    MessagePact deEstoque(MessagePactBuilder pacto) {
        return pacto.expectsToReceive("uma reserva em risco").withContent(evento("ReservaEmRisco", dados -> { })).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "deEstoque")
    void estoque(List<Message> mensagens) {
        EventosDeContrato.entregar(mensagens, saga::receber);
        verify(fila).priorizar(PEDIDO);
    }
}
