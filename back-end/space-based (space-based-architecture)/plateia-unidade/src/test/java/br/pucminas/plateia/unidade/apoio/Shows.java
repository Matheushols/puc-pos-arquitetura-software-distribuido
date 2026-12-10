package br.pucminas.plateia.unidade.apoio;

import br.pucminas.plateia.modelo.TipoSetor;
import br.pucminas.plateia.unidade.show.PedidoShow;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** A small "Turnê Horizonte" with the prices of section 15.1: same rules, fewer seats, so tests stay fast. */
public final class Shows {

    private Shows() {
    }

    /** Sector ids get the prefix, so several shows can live in one cluster. */
    public static PedidoShow turne(String id, String prefixo, Instant abertura, int capacidadePista) {
        return new PedidoShow(id, "Turnê Horizonte", "Mineirão, Belo Horizonte", abertura,
                abertura.plus(Duration.ofDays(60)), new BigDecimal("0.10"), List.of(
                new PedidoShow.PedidoSetor(prefixo + "PISTA", "Pista", TipoSetor.PISTA, new BigDecimal("380.00"),
                        capacidadePista, null),
                new PedidoShow.PedidoSetor(prefixo + "CI", "Cadeira Inferior", TipoSetor.NUMERADO,
                        new BigDecimal("520.00"), 600, List.of(new PedidoShow.PedidoBloco("C", 20, 30))),
                new PedidoShow.PedidoSetor(prefixo + "CS", "Cadeira Superior", TipoSetor.NUMERADO,
                        new BigDecimal("290.00"), 200, List.of(new PedidoShow.PedidoBloco("A", 10, 20)))));
    }
}
