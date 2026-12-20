package br.pucminas.balcao.lojas.separacao;

import br.pucminas.balcao.lojas.cadastro.Loja;
import br.pucminas.balcao.lojas.cadastro.Lojas;
import br.pucminas.balcao.lojas.eventos.Outbox;
import br.pucminas.balcao.lojas.eventos.Publicados.ItemSemProduto;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoCancelado;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoEmSeparacao;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoExpirado;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoProntoParaRetirada;
import br.pucminas.balcao.lojas.eventos.Rastro;
import br.pucminas.balcao.lojas.prazos.PrazoDeSeparacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * RF07. Lojas is the one that closes an order it has received: picking up, expiring and cancelling all take the same
 * row lock, so an order cancelled in the app can never also be handed over.
 */
@Service
public class FilaDeSeparacao {

    private final Separacoes separacoes;
    private final Lojas lojas;
    private final Outbox outbox;
    private final Clock relogio;
    private final ZoneId fuso;

    public FilaDeSeparacao(Separacoes separacoes, Lojas lojas, Outbox outbox, Clock relogio,
                           @Value("${balcao.fuso}") ZoneId fuso) {
        this.separacoes = separacoes;
        this.lojas = lojas;
        this.outbox = outbox;
        this.relogio = relogio;
        this.fuso = fuso;
    }

    @Transactional
    public void pedidoCriado(Separacao nova) {
        separacoes.inserir(nova);
    }

    /** The hour counts from the payment. {@code PedidoCriado} may still be on its way: then the consumer tries again. */
    @Transactional
    public void pagamentoResolvido(UUID pedidoId, Instant pagoEm) {
        Separacao separacao = separacoes.travar(pedidoId)
                .orElseThrow(() -> new IllegalStateException("Pedido " + pedidoId + " ainda não chegou."));
        if (separacao.status() != StatusSeparacao.AGUARDANDO_PAGAMENTO) {
            return;
        }
        Loja loja = lojas.buscar(separacao.lojaId()).orElseThrow();
        Instant prazo = new PrazoDeSeparacao(fuso, loja.abertura()).para(pagoEm);
        separacoes.receber(pedidoId, relogio.instant(), prazo, Rastro.atual());
        outbox.publicar(pedidoId, new PedidoEmSeparacao(pedidoId, separacao.lojaId(), prazo));
    }

    /** It never reached the store, so there is nothing to announce. */
    @Transactional
    public void descartar(UUID pedidoId) {
        separacoes.travar(pedidoId).filter(s -> s.status() == StatusSeparacao.AGUARDANDO_PAGAMENTO)
                .ifPresent(s -> separacoes.mudarStatus(pedidoId, StatusSeparacao.CANCELADA));
    }

    @Transactional
    public void priorizar(UUID pedidoId) {
        separacoes.priorizar(pedidoId);
    }

    @Transactional
    public Separacao pronta(int lojaId, UUID pedidoId) {
        Separacao separacao = exigir(lojaId, pedidoId, StatusSeparacao.A_SEPARAR);
        Instant agora = relogio.instant();
        separacoes.marcarPronta(pedidoId, agora);
        outbox.publicar(pedidoId, new PedidoProntoParaRetirada(pedidoId, lojaId, agora), separacao.traceparent());
        return separacoes.buscar(pedidoId).orElseThrow();
    }

    /** Section 11.4. Without any item left there is no order to keep. */
    @Transactional
    public Separacao semProduto(int lojaId, UUID pedidoId, String sku) {
        Separacao separacao = exigir(lojaId, pedidoId, StatusSeparacao.A_SEPARAR);
        if (separacao.itens().stream().noneMatch(item -> item.sku().equals(sku))) {
            throw new RetiradaRecusadaException("item-fora-do-pedido", "O item não está no pedido.");
        }
        separacoes.tirarItens(pedidoId, List.of(sku), "SEM_PRODUTO");
        outbox.publicar(pedidoId, new ItemSemProduto(pedidoId, lojaId, sku), separacao.traceparent());
        if (separacao.itens().size() == 1) {
            cancelar(separacao, "a loja não encontrou os produtos");
        }
        return separacoes.buscar(pedidoId).orElseThrow();
    }

    /** The customer asked; if the order has already left the store, the request comes too late and is ignored. */
    @Transactional
    public void cancelamentoSolicitado(UUID pedidoId) {
        separacoes.travar(pedidoId).filter(s -> s.status().aberta()).ifPresent(s -> cancelar(s, "a seu pedido"));
    }

    @Transactional
    public int expirarProntasAntesDe(Instant limite) {
        List<UUID> vencidas = separacoes.travarProntasAntesDe(limite);
        for (UUID pedidoId : vencidas) {
            Separacao separacao = separacoes.buscar(pedidoId).orElseThrow();
            separacoes.mudarStatus(pedidoId, StatusSeparacao.EXPIRADA);
            outbox.publicar(pedidoId, new PedidoExpirado(pedidoId, separacao.lojaId()), separacao.traceparent());
        }
        return vencidas.size();
    }

    private void cancelar(Separacao separacao, String motivo) {
        separacoes.mudarStatus(separacao.pedidoId(), StatusSeparacao.CANCELADA);
        outbox.publicar(separacao.pedidoId(), new PedidoCancelado(separacao.pedidoId(), separacao.lojaId(), motivo),
                separacao.traceparent());
    }

    private Separacao exigir(int lojaId, UUID pedidoId, StatusSeparacao status) {
        Separacao separacao = separacoes.travar(pedidoId).filter(s -> s.lojaId() == lojaId)
                .orElseThrow(PedidoNaoEncontradoException::new);
        if (separacao.status() != status) {
            throw new RetiradaRecusadaException("situacao-do-pedido", "O pedido está " + separacao.status() + ".");
        }
        return separacao;
    }
}
