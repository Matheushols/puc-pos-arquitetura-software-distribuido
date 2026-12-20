package br.pucminas.balcao.pedidos.aplicacao;

import br.pucminas.balcao.pedidos.dominio.ItemPedido;
import br.pucminas.balcao.pedidos.dominio.Pedido;
import br.pucminas.balcao.pedidos.eventos.Outbox;
import br.pucminas.balcao.pedidos.eventos.Publicados.CancelamentoSolicitado;
import br.pucminas.balcao.pedidos.eventos.Publicados.PedidoCriado;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** RF03 and the customer's side of RF09. */
@Service
public class Pedidos {

    private static final int TENTATIVAS_DE_CODIGO = 5;

    private final RepositorioDePedidos repositorio;
    private final ConsultaDeEstoque estoque;
    private final Outbox outbox;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public Pedidos(RepositorioDePedidos repositorio, ConsultaDeEstoque estoque, Outbox outbox,
                   TransactionTemplate transacao, Clock relogio) {
        this.repositorio = repositorio;
        this.estoque = estoque;
        this.outbox = outbox;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** Who pays and who may pick up. The card is a token of the payment gateway, never a number. */
    public record Cliente(UUID id, String nome, String referencia, String cartao, String autorizado) {
    }

    public Pedido criar(Cliente cliente, int lojaId, List<ItemPedido> itens, boolean descontoPendente, String chave) {
        Optional<Pedido> repetido = chave == null ? Optional.empty() : repositorio.daChave(cliente.id(), chave);
        if (repetido.isPresent()) {
            return repetido.get();
        }
        Pedido.novo(cliente.id(), lojaId, itens, descontoPendente, relogio.instant());   // the rules, before any call
        itens.forEach(item -> exigirDisponivel(item, lojaId));
        return gravar(cliente, lojaId, itens, descontoPendente, chave);
    }

    private void exigirDisponivel(ItemPedido item, int lojaId) {
        estoque.lojasProximasSeFaltar(item.sku(), lojaId, item.quantidade()).ifPresent(lojas -> {
            throw new SemDisponivelException(item.sku(), lojas);
        });
    }

    /** A collision is either a pickup code already in use or the same request arriving twice at the same time. */
    private Pedido gravar(Cliente cliente, int lojaId, List<ItemPedido> itens, boolean descontoPendente, String chave) {
        for (int tentativa = 1; ; tentativa++) {
            Pedido pedido = Pedido.novo(cliente.id(), lojaId, itens, descontoPendente, relogio.instant());
            try {
                transacao.executeWithoutResult(status -> {
                    repositorio.inserir(pedido, chave);
                    outbox.publicar(pedido.id(), PedidoCriado.de(pedido, cliente));
                });
                return pedido;
            } catch (DuplicateKeyException colisao) {
                Optional<Pedido> simultaneo =
                        chave == null ? Optional.empty() : repositorio.daChave(cliente.id(), chave);
                if (simultaneo.isPresent()) {
                    return simultaneo.get();
                }
                if (tentativa == TENTATIVAS_DE_CODIGO) {
                    throw colisao;
                }
            }
        }
    }

    /** Returns false when the order is not at the store: too early to cancel, or too late. */
    public boolean pedirCancelamento(UUID id) {
        return Boolean.TRUE.equals(transacao.execute(status -> {
            Pedido pedido = repositorio.travar(id).orElseThrow();
            if (!pedido.status().naLoja()) {
                return false;
            }
            outbox.publicar(id, new CancelamentoSolicitado(id, pedido.lojaId()));
            return true;
        }));
    }
}
