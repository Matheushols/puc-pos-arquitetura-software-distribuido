package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** A temporary hold of 1 to 4 tickets of one sector (RN06, RN07). Every change raises the version. */
public record Reserva(
        String reservaId,
        String showId,
        String setorId,
        List<ItemReserva> itens,
        BigDecimal subtotal,
        BigDecimal taxa,
        BigDecimal total,
        Instant criadaEm,
        Instant expiraEm,
        EstadoReserva estado,
        String idPagamento,
        List<String> ingressos,
        long versao) implements Serializable {

    public Reserva {
        itens = List.copyOf(itens);
        ingressos = ingressos == null ? List.of() : List.copyOf(ingressos);
    }

    public boolean ativa() {
        return estado == EstadoReserva.ATIVA;
    }

    public boolean venceu(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    public int quantidade() {
        return itens.size();
    }

    public int meias() {
        return (int) itens.stream().filter(ItemReserva::meia).count();
    }

    public List<String> lugares() {
        return itens.stream().map(ItemReserva::lugarId).toList();
    }

    public Reserva pagar(String pagamento, List<ItemReserva> itensVendidos, List<String> codigos) {
        return new Reserva(reservaId, showId, setorId, itensVendidos, subtotal, taxa, total, criadaEm, expiraEm,
                EstadoReserva.PAGA, pagamento, codigos, versao + 1);
    }

    public Reserva expirar() {
        return comEstado(EstadoReserva.EXPIRADA, idPagamento);
    }

    /** RN12: a payment confirmed after the expiry is refunded. */
    public Reserva estornar(String pagamento) {
        return comEstado(EstadoReserva.ESTORNADA, pagamento);
    }

    private Reserva comEstado(EstadoReserva novo, String pagamento) {
        return new Reserva(reservaId, showId, setorId, itens, subtotal, taxa, total, criadaEm, expiraEm,
                novo, pagamento, ingressos, versao + 1);
    }
}
