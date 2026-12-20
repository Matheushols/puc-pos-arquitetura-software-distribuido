package br.pucminas.balcao.pagamentos.eventos;

import br.pucminas.balcao.pagamentos.aplicacao.Pagamentos;
import br.pucminas.balcao.pagamentos.dominio.Pagamento;
import br.pucminas.balcao.pagamentos.dominio.StatusPagamento;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** The events of the other services that move money (section 11.2). */
@Component
public class OuvintesDaSaga {

    private final ObjectMapper json;
    private final Processados processados;
    private final Pagamentos pagamentos;

    public OuvintesDaSaga(ObjectMapper json, Processados processados, Pagamentos pagamentos) {
        this.json = json;
        this.processados = processados;
        this.pagamentos = pagamentos;
    }

    record PedidoCriado(String cartao, String clienteRef, boolean descontoPendente, boolean pagoNaRetirada,
                        List<Pagamento.Item> itens) {
    }

    record ItemSemProduto(String sku) {
    }

    record PedidoRetirado(List<ItemRetirado> itensRetirados, String comprovante) {
        record ItemRetirado(String sku) {
        }
    }

    @KafkaListener(topics = {"balcao.pedidos", "balcao.estoque", "balcao.lojas"})
    public void receber(String mensagem) {
        Evento evento = Evento.ler(json, mensagem);
        if (!processados.contem(evento.id())) {
            aplicar(evento);
        }
    }

    private void aplicar(Evento evento) {
        switch (evento.tipo()) {
            case "PedidoCriado" -> pagamentos.pedidoCriado(evento.id(), novo(evento));
            case "EstoqueReservado" -> pagamentos.estoqueReservado(evento.id(), evento.pedidoId());
            case "ItemSemProduto" -> pagamentos.itemSemProduto(evento.id(), evento.pedidoId(),
                    evento.dadosComo(json, ItemSemProduto.class).sku());
            case "PedidoRetirado" -> {
                PedidoRetirado retirado = evento.dadosComo(json, PedidoRetirado.class);
                pagamentos.pedidoRetirado(evento.id(), evento.pedidoId(), new Pagamentos.Retirada(
                        retirado.itensRetirados().stream().map(PedidoRetirado.ItemRetirado::sku).toList(),
                        retirado.comprovante()));
            }
            case "PedidoExpirado", "PedidoCancelado" -> pagamentos.cancelar(evento.id(), evento.pedidoId());
            case "PedidoDevolvido" -> pagamentos.devolvido(evento.id(), evento.pedidoId());
            default -> { }   // events of the saga that do not move money
        }
    }

    private Pagamento novo(Evento evento) {
        PedidoCriado pedido = evento.dadosComo(json, PedidoCriado.class);
        return new Pagamento(evento.pedidoId(), pedido.cartao(), pedido.clienteRef(), pedido.descontoPendente(),
                pedido.pagoNaRetirada(), null, BigDecimal.ZERO, BigDecimal.ZERO, StatusPagamento.PENDENTE, pedido.itens());
    }
}
