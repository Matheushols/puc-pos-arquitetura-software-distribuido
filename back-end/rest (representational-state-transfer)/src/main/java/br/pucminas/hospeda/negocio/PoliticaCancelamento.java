package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.DiariaReservada;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.Reserva;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * RN06: free until 23:59 of the n-th day before arrival, in the hotel's time zone. After that, the first night
 * with the service fee.
 */
public final class PoliticaCancelamento {

    /** The first instant at which cancelling is no longer free. */
    public Instant fimDoPrazoGratuito(Reserva reserva, Hotel hotel) {
        return reserva.estadia().chegada()
                .minusDays(hotel.diasCancelamentoGratis() - 1L)
                .atStartOfDay(hotel.fuso())
                .toInstant();
    }

    public boolean gratuito(Reserva reserva, Hotel hotel, Instant agora) {
        return agora.isBefore(fimDoPrazoGratuito(reserva, hotel));
    }

    public BigDecimal multa(Reserva reserva, Hotel hotel, Instant agora) {
        if (gratuito(reserva, hotel, agora)) {
            return BigDecimal.ZERO.setScale(2);
        }
        DiariaReservada primeira = reserva.primeiraDiaria();
        return primeira.tarifa().add(Preco.percentual(primeira.tarifa(), hotel.taxaServicoPct()));
    }
}
