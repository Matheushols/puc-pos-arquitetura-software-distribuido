package br.pucminas.balcao.lojas.eventos;

import br.pucminas.balcao.lojas.separacao.FilaDeSeparacao;
import br.pucminas.balcao.lojas.separacao.Separacao;
import br.pucminas.balcao.lojas.separacao.StatusSeparacao;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** The events of the other services that reach the store (section 11.2). */
@Component
public class OuvintesDaSaga {

    private final ObjectMapper json;
    private final Processados processados;
    private final FilaDeSeparacao fila;

    public OuvintesDaSaga(ObjectMapper json, Processados processados, FilaDeSeparacao fila) {
        this.json = json;
        this.processados = processados;
        this.fila = fila;
    }

    record PedidoCriado(String codigoRetirada, int lojaId, String clienteNome, String autorizado,
                        boolean descontoPendente, boolean pagoNaRetirada, List<Separacao.Item> itens) {
    }

    @KafkaListener(topics = {"balcao.pedidos", "balcao.pagamentos", "balcao.estoque"})
    public void receber(String mensagem) {
        Evento evento = Evento.ler(json, mensagem);
        processados.umaVez(evento.id(), () -> aplicar(evento));
    }

    private void aplicar(Evento evento) {
        switch (evento.tipo()) {
            case "PedidoCriado" -> fila.pedidoCriado(nova(evento));
            case "PagamentoPreAutorizado", "PagamentoNaRetirada" ->
                    fila.pagamentoResolvido(evento.pedidoId(), evento.instante());
            case "PagamentoRecusado", "EstoqueIndisponivel" -> fila.descartar(evento.pedidoId());
            case "CancelamentoSolicitado" -> fila.cancelamentoSolicitado(evento.pedidoId());
            case "ReservaEmRisco" -> fila.priorizar(evento.pedidoId());
            default -> { }   // events of the saga that do not concern the store
        }
    }

    private Separacao nova(Evento evento) {
        PedidoCriado pedido = evento.dadosComo(json, PedidoCriado.class);
        return new Separacao(evento.pedidoId(), pedido.lojaId(), pedido.codigoRetirada(), pedido.clienteNome(),
                pedido.autorizado(), pedido.descontoPendente(), pedido.pagoNaRetirada(),
                StatusSeparacao.AGUARDANDO_PAGAMENTO, false, null, null, null, null, pedido.itens());
    }
}
