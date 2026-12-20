package br.pucminas.balcao.estoque.comandos;

import br.pucminas.balcao.estoque.eventos.Outbox;
import br.pucminas.balcao.estoque.eventos.Publicados.EstoqueIndisponivel;
import br.pucminas.balcao.estoque.eventos.Publicados.EstoqueReservado;
import br.pucminas.balcao.estoque.eventos.Publicados.ReservaEmRisco;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The command side: the part of the saga that belongs to Estoque (section 11). */
@Service
public class Reservas {

    private static final Duration VALIDADE_DEPOIS_DE_PRONTO = Duration.ofDays(3);   // RN06

    private final Saldos saldos;
    private final Outbox outbox;

    public Reservas(Saldos saldos, Outbox outbox) {
        this.saldos = saldos;
        this.outbox = outbox;
    }

    public record Item(String sku, int quantidade) {
    }

    /** All the items or none: a half reserved order would only be undone later. */
    @Transactional
    public void reservar(UUID pedidoId, int lojaId, List<Item> itens) {
        List<String> emFalta = new ArrayList<>();
        List<SaldoLoja> novos = new ArrayList<>();
        for (Item item : itens.stream().sorted(Comparator.comparing(Item::sku)).toList()) {
            Optional<SaldoLoja> saldo = saldos.travar(item.sku(), lojaId).filter(s -> s.atende(item.quantidade()));
            saldo.map(s -> s.reservar(item.quantidade())).ifPresentOrElse(novos::add, () -> emFalta.add(item.sku()));
        }
        if (!emFalta.isEmpty()) {
            outbox.publicar(pedidoId, new EstoqueIndisponivel(pedidoId, lojaId, emFalta));
            return;
        }
        novos.forEach(saldos::salvar);
        itens.forEach(item -> saldos.reservar(new Reserva(pedidoId, item.sku(), lojaId, item.quantidade())));
        outbox.publicar(pedidoId, new EstoqueReservado(pedidoId, lojaId));
    }

    @Transactional
    public void liberar(UUID pedidoId) {
        saldos.travarAtivas(pedidoId).forEach(this::liberar);
    }

    @Transactional
    public void liberar(UUID pedidoId, Collection<String> skus) {
        saldos.travarAtivas(pedidoId).stream().filter(r -> skus.contains(r.sku())).forEach(this::liberar);
    }

    /**
     * Picked up: the reservation is over, but it keeps holding the units until the monolith writes the physical exit.
     * Letting go earlier would offer, for a moment, what the customer is already carrying.
     */
    @Transactional
    public void baixar(UUID pedidoId, Collection<String> retirados) {
        for (Reserva reserva : saldos.travarAtivas(pedidoId)) {
            if (retirados.contains(reserva.sku())) {
                saldos.baixar(reserva);
            } else {
                liberar(reserva);
            }
        }
    }

    @Transactional
    public void pedidoPronto(UUID pedidoId, Instant prontoEm) {
        saldos.prorrogarAte(pedidoId, prontoEm.plus(VALIDADE_DEPOIS_DE_PRONTO));
    }

    @Transactional
    public List<Reserva> proximaSaidaFisica() {
        return saldos.proximaSaidaFisica();
    }

    @Transactional
    public void confirmarSaidaFisica(List<Reserva> saida) {
        saida.stream().filter(saldos::confirmarSaida).forEach(this::devolverAoSaldo);
    }

    /** Section 10.4: the till sold more than the safety unit covers, so the store hears which orders are at risk. */
    @Transactional
    public void avisarRisco(SaldoLoja antes, SaldoLoja depois) {
        if (antes.disponivel() >= 0 && depois.disponivel() < 0) {
            saldos.ativas(depois.sku(), depois.lojaId()).forEach(reserva -> outbox.publicar(reserva.pedidoId(),
                    new ReservaEmRisco(reserva.pedidoId(), reserva.lojaId(), reserva.sku(), depois.fisico())));
        }
    }

    private void liberar(Reserva reserva) {
        saldos.liberar(reserva);
        devolverAoSaldo(reserva);
    }

    private void devolverAoSaldo(Reserva reserva) {
        saldos.travar(reserva.sku(), reserva.lojaId())
                .ifPresent(saldo -> saldos.salvar(saldo.devolver(reserva.quantidade())));
    }
}
