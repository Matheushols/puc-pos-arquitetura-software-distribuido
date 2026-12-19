package br.pucminas.martelo.aplicacao;

import java.math.BigDecimal;
import java.time.Instant;

import br.pucminas.martelo.dominio.MotivoRecusa;

/** One line of the evidence log. {@code sequencia} only exists for an accepted bid, {@code motivo} for a refused one. */
public record LanceRegistrado(String leilao, int lote, String comprador, String idCliente, BigDecimal valorPorCabeca,
                              Long sequencia, MotivoRecusa motivo, Long seqConhecida, Instant recebidoEm,
                              String instancia) {

    public boolean aceito() {
        return sequencia != null;
    }
}
