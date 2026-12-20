package br.pucminas.balcao.pedidos.aplicacao;

import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.dominio.StatusPedido;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * How the order follows the saga (sections 11.2 and 17.1). Pedidos commands nobody: it only records what the others
 * announce and tells the customer. Runs inside the transaction of the event.
 */
@Service
public class Acompanhamento {

    private static final Locale BRASIL = Locale.of("pt", "BR");

    private final RepositorioDePedidos pedidos;
    private final Clock relogio;

    public Acompanhamento(RepositorioDePedidos pedidos, Clock relogio) {
        this.pedidos = pedidos;
        this.relogio = relogio;
    }

    public void avancar(UUID id, StatusPedido destino, String aviso) {
        Pedido pedido = pedidos.travar(id).orElseThrow();
        if (!pedido.status().podeIrPara(destino)) {
            return;
        }
        pedidos.mudarStatus(id, destino);
        if (aviso != null) {
            avisar(id, aviso);
        }
    }

    public void emSeparacao(UUID id, Instant prazo) {
        pedidos.travar(id).orElseThrow();
        pedidos.definirPrazo(id, prazo);
    }

    public void itemSemProduto(UUID id, String sku) {
        Pedido pedido = pedidos.travar(id).orElseThrow();
        pedidos.removerItem(id, sku);
        avisar(id, "A loja não encontrou %s. O item saiu do pedido e não será cobrado. Você pode manter o resto ou cancelar."
                .formatted(nome(pedido, sku)));
    }

    /** RN04: without the prescription the item stays at the store and is not charged. */
    public void retirado(UUID id, List<String> semReceita) {
        Pedido pedido = pedidos.travar(id).orElseThrow();
        for (String sku : semReceita) {
            pedidos.removerItem(id, sku);
            avisar(id, "%s ficou na loja por falta de receita e não foi cobrado.".formatted(nome(pedido, sku)));
        }
        avancar(id, StatusPedido.RETIRADO, null);
    }

    public void pago(UUID id, BigDecimal valor, boolean descontoPendente) {
        pedidos.fechar(id, valor, descontoPendente);
        avancar(id, StatusPedido.CONCLUIDO, "Pagamento de " + reais(valor) + " concluído. Obrigado!");
    }

    public void estornado(UUID id, BigDecimal valor) {
        avisar(id, "Devolução recebida. Estorno de " + reais(valor) + " a caminho.");
    }

    private void avisar(UUID id, String texto) {
        pedidos.avisar(id, texto, relogio.instant());
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor);
    }

    private static String nome(Pedido pedido, String sku) {
        return pedido.itens().stream().filter(item -> item.sku().equals(sku)).map(item -> item.nome())
                .findFirst().orElse("Um item");
    }
}
