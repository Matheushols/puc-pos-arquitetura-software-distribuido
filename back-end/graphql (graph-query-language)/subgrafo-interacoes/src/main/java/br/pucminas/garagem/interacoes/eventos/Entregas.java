package br.pucminas.garagem.interacoes.eventos;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import br.pucminas.garagem.interacoes.dominio.AlertaDePreco;
import br.pucminas.garagem.interacoes.dominio.Alertas;
import br.pucminas.garagem.interacoes.dominio.Proposta;
import br.pucminas.garagem.interacoes.dominio.PropostaRecebida;
import reactor.core.publisher.Flux;

/** Takes the events to the open subscriptions. Each user only receives what is addressed to them. */
@Component
public class Entregas {

    private static final Logger LOG = LoggerFactory.getLogger(Entregas.class);

    private final Alertas alertas;
    private final Clock relogio;
    private final Assinantes<AlertaDePreco> compradores = new Assinantes<>();
    private final Assinantes<Proposta> vendedores = new Assinantes<>();

    Entregas(Alertas alertas, Clock relogio) {
        this.alertas = alertas;
        this.relogio = relogio;
    }

    /**
     * First what was missed while disconnected, then the live drops. The subscription is registered before the
     * pending ones are read, so nothing slips between the two, and the repeated ones are dropped by id.
     */
    public Flux<AlertaDePreco> quedasDePreco(UUID compradorId) {
        return Flux.<AlertaDePreco>create(saida -> {
            Set<Long> enviados = ConcurrentHashMap.newKeySet();
            Consumer<AlertaDePreco> entregar = alerta -> {
                if (enviados.add(alerta.id())) {
                    saida.next(alerta);
                }
            };
            saida.onDispose(compradores.registrar(compradorId, entregar));
            List<AlertaDePreco> pendentes = alertas.pendentes(compradorId);
            pendentes.forEach(entregar);
            marcarEntregues(pendentes);
        });
    }

    public Flux<Proposta> propostasRecebidas(UUID vendedorId) {
        return Flux.create(saida -> saida.onDispose(vendedores.registrar(vendedorId, saida::next)));
    }

    void precos(List<AlertaDePreco> novos) {
        if (novos.isEmpty()) {
            return;
        }
        List<AlertaDePreco> entregues = novos.stream()
                .filter(alerta -> compradores.entregar(alerta.compradorId(), alerta)).toList();
        marcarEntregues(entregues);
        LOG.info("queda de preço: {} favoritos, {} com o app aberto", novos.size(), entregues.size());
    }

    /** Only after the commit: the seller is never told about a proposal that was rolled back. */
    @TransactionalEventListener
    void propostaRecebida(PropostaRecebida evento) {
        vendedores.entregar(evento.vendedorId(), evento.proposta());
    }

    private void marcarEntregues(List<AlertaDePreco> entregues) {
        if (!entregues.isEmpty()) {
            alertas.marcarEntregues(entregues.stream().map(AlertaDePreco::id).toList(), relogio.instant());
        }
    }
}
