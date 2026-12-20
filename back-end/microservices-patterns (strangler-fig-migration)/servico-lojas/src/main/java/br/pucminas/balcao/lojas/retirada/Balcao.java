package br.pucminas.balcao.lojas.retirada;

import br.pucminas.balcao.lojas.eventos.Outbox;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoDevolvido;
import br.pucminas.balcao.lojas.eventos.Publicados.PedidoRetirado;
import br.pucminas.balcao.lojas.retirada.ConsultaDePagamento.Previa;
import br.pucminas.balcao.lojas.separacao.PedidoNaoEncontradoException;
import br.pucminas.balcao.lojas.separacao.RetiradaRecusadaException;
import br.pucminas.balcao.lojas.separacao.Separacao;
import br.pucminas.balcao.lojas.separacao.Separacao.Item;
import br.pucminas.balcao.lojas.separacao.Separacoes;
import br.pucminas.balcao.lojas.separacao.StatusSeparacao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** RF08: what happens at the counter. */
@Service
public class Balcao {

    private final Separacoes separacoes;
    private final ConsultaDePagamento pagamentos;
    private final Outbox outbox;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    Balcao(Separacoes separacoes, ConsultaDePagamento pagamentos, Outbox outbox, TransactionTemplate transacao,
           Clock relogio) {
        this.separacoes = separacoes;
        this.pagamentos = pagamentos;
        this.outbox = outbox;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    /** Who is attending. The CRF is present only for a pharmacist. */
    public record Atendente(int lojaId, String crf, String token) {
    }

    /**
     * @param receitasConferidas the products whose prescription the pharmacist has in hand
     * @param comprovantePdv     receipt of the till, for the orders paid at the store (RN03)
     * @param aceitaValorCheio   the customer heard that the discount is still out and wants to go on (RN12)
     */
    public record Pedido(String codigo, String nomeNoDocumento, Set<String> receitasConferidas, String comprovantePdv,
                         boolean aceitaValorCheio) {
    }

    public record ValorNoBalcao(BigDecimal valor, boolean descontoPendente, List<String> itensSemReceita, String aviso) {
    }

    public ValorNoBalcao previa(UUID pedidoId, Set<String> receitas, Atendente atendente) {
        Separacao separacao = pronta(separacoes.buscar(pedidoId), atendente.lojaId());
        List<String> semReceita = semReceita(separacao, receitas);
        Previa previa = pagamentos.previa(pedidoId, semReceita, atendente.token()).orElseThrow(() ->
                new RetiradaRecusadaException("valor-indisponivel", "Não foi possível calcular o valor agora."));
        return new ValorNoBalcao(previa.valor(), previa.descontoPendente(), semReceita,
                previa.descontoPendente() ? avisoDeValorCheio(previa.valor()) : null);
    }

    /** The question to Pagamentos stays out of the transaction: it may take 3 seconds (section 12.1). */
    public void retirar(UUID pedidoId, Pedido pedido, Atendente atendente) {
        Separacao separacao = pronta(separacoes.buscar(pedidoId), atendente.lojaId());
        conferirQuemRetira(separacao, pedido);
        List<String> semReceita = semReceita(separacao, pedido.receitasConferidas());
        if (separacao.descontoPendente() && !pedido.aceitaValorCheio()) {
            exigirDesconto(pedidoId, semReceita, atendente.token());
        }
        transacao.executeWithoutResult(status -> entregar(
                pronta(separacoes.travar(pedidoId), atendente.lojaId()), semReceita, pedido, atendente));
    }

    private void conferirQuemRetira(Separacao separacao, Pedido pedido) {
        if (!separacao.codigoRetirada().equalsIgnoreCase(pedido.codigo())) {
            throw new RetiradaRecusadaException("codigo-invalido", "O código não é o deste pedido.");
        }
        if (!separacao.podeSerRetiradaPor(pedido.nomeNoDocumento())) {
            throw new RetiradaRecusadaException("pessoa-nao-autorizada",
                    "O documento não é da cliente nem da pessoa indicada no pedido.");
        }
    }

    private void exigirDesconto(UUID pedidoId, List<String> semReceita, String token) {
        Optional<Previa> previa = pagamentos.previa(pedidoId, semReceita, token);
        if (previa.isEmpty() || previa.get().descontoPendente()) {
            BigDecimal valor = previa.map(Previa::valor).orElse(null);
            throw new RetiradaRecusadaException("desconto-ainda-pendente", avisoDeValorCheio(valor), valor);
        }
    }

    private void entregar(Separacao separacao, List<String> semReceita, Pedido pedido, Atendente atendente) {
        List<Item> entregues = separacao.itens().stream().filter(item -> !semReceita.contains(item.sku())).toList();
        boolean comReceita = entregues.stream().anyMatch(Item::exigeReceita);
        if (entregues.isEmpty()) {
            throw new RetiradaRecusadaException("receita-nao-apresentada", "Nenhum item pode ser entregue sem a receita.");
        }
        if (comReceita && atendente.crf() == null) {
            throw new RetiradaRecusadaException("farmaceutico-obrigatorio", "A receita precisa ser conferida pelo farmacêutico.");
        }
        if (separacao.pagoNaRetirada() && (pedido.comprovantePdv() == null || pedido.comprovantePdv().isBlank())) {
            throw new RetiradaRecusadaException("pagamento-no-caixa", "O pedido precisa ser pago no caixa antes da entrega.");
        }
        Instant agora = relogio.instant();
        separacoes.tirarItens(separacao.pedidoId(), semReceita, "SEM_RECEITA");
        separacoes.marcarRetirada(separacao.pedidoId(), agora, comReceita ? atendente.crf() : null,
                entregues.stream().anyMatch(Item::retemReceita));
        outbox.publicar(separacao.pedidoId(), new PedidoRetirado(separacao.pedidoId(), separacao.lojaId(),
                entregues.stream().map(item -> new PedidoRetirado.Item(item.sku(), item.quantidade())).toList(),
                semReceita, separacao.descontoPendente(), separacao.pagoNaRetirada() ? pedido.comprovantePdv() : null,
                agora), separacao.traceparent());
    }

    public void devolver(UUID pedidoId, Atendente atendente) {
        transacao.executeWithoutResult(status -> {
            Separacao separacao = daLoja(separacoes.travar(pedidoId), atendente.lojaId());
            if (separacao.status() != StatusSeparacao.RETIRADA) {
                throw new RetiradaRecusadaException("situacao-do-pedido", "Só um pedido retirado pode ser devolvido.");
            }
            separacoes.mudarStatus(pedidoId, StatusSeparacao.DEVOLVIDA);
            outbox.publicar(pedidoId, new PedidoDevolvido(pedidoId, separacao.lojaId()), separacao.traceparent());
        });
    }

    /** RN04: what needs a prescription and did not bring one. */
    private static List<String> semReceita(Separacao separacao, Set<String> receitas) {
        return separacao.itens().stream().filter(item -> item.exigeReceita() && !receitas.contains(item.sku()))
                .map(Item::sku).toList();
    }

    private static Separacao pronta(Optional<Separacao> encontrada, int lojaId) {
        Separacao separacao = daLoja(encontrada, lojaId);
        if (separacao.status() != StatusSeparacao.PRONTA) {
            throw new RetiradaRecusadaException("situacao-do-pedido", "O pedido está " + separacao.status() + ".");
        }
        return separacao;
    }

    private static Separacao daLoja(Optional<Separacao> encontrada, int lojaId) {
        return encontrada.filter(s -> s.lojaId() == lojaId).orElseThrow(PedidoNaoEncontradoException::new);
    }

    private static String avisoDeValorCheio(BigDecimal valor) {
        return "O desconto do laboratório continua indisponível. Avise a cliente: será cobrado o valor cheio"
                + (valor == null ? "." : ", R$ " + valor.toPlainString().replace('.', ',') + ".");
    }
}
