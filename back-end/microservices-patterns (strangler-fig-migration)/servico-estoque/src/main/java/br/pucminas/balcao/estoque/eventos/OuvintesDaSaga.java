package br.pucminas.balcao.estoque.eventos;

import br.pucminas.balcao.estoque.comandos.Reservas;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** The events of the other services that Estoque reacts to (section 11.2). */
@Component
public class OuvintesDaSaga {

    private final ObjectMapper json;
    private final Processados processados;
    private final Reservas reservas;

    public OuvintesDaSaga(ObjectMapper json, Processados processados, Reservas reservas) {
        this.json = json;
        this.processados = processados;
        this.reservas = reservas;
    }

    record PedidoCriado(int lojaId, List<Reservas.Item> itens) {
    }

    record ItemSemProduto(String sku) {
    }

    record PedidoProntoParaRetirada(Instant prontoEm) {
    }

    record PedidoRetirado(List<Reservas.Item> itensRetirados) {
    }

    @KafkaListener(topics = {"balcao.pedidos", "balcao.pagamentos", "balcao.lojas"})
    public void receber(String mensagem) {
        Evento evento = Evento.ler(json, mensagem);
        processados.umaVez(evento.id(), () -> aplicar(evento));
    }

    private void aplicar(Evento evento) {
        switch (evento.tipo()) {
            case "PedidoCriado" -> {
                PedidoCriado pedido = evento.dadosComo(json, PedidoCriado.class);
                reservas.reservar(evento.pedidoId(), pedido.lojaId(), pedido.itens());
            }
            case "PagamentoRecusado", "PedidoExpirado", "PedidoCancelado" -> reservas.liberar(evento.pedidoId());
            case "ItemSemProduto" -> reservas.liberar(evento.pedidoId(),
                    List.of(evento.dadosComo(json, ItemSemProduto.class).sku()));
            case "PedidoProntoParaRetirada" -> reservas.pedidoPronto(evento.pedidoId(),
                    evento.dadosComo(json, PedidoProntoParaRetirada.class).prontoEm());
            case "PedidoRetirado" -> reservas.baixar(evento.pedidoId(),
                    evento.dadosComo(json, PedidoRetirado.class).itensRetirados().stream().map(Reservas.Item::sku).toList());
            default -> { }   // events of the saga that do not concern Estoque
        }
    }
}
