package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * One ticket of a reservation. Standing tickets have no seat until the sale. The CPF is only kept as a keyed hash
 * (to count quotas) and encrypted (for the gate to check the half price document).
 */
public record ItemReserva(
        String lugarId,
        String hashCpf,
        String cpfCifrado,
        TipoIngresso tipo,
        BigDecimal preco) implements Serializable {

    public ItemReserva comLugar(String id) {
        return new ItemReserva(id, hashCpf, cpfCifrado, tipo, preco);
    }

    public boolean meia() {
        return tipo == TipoIngresso.MEIA;
    }
}
