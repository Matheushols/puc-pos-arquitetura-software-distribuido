package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.time.Instant;

/** RN13: one ticket, one signed QR code, one entrance. */
public record Ingresso(
        String codigo,
        String reservaId,
        String showId,
        String setorId,
        String lugarId,
        TipoIngresso tipo,
        String hashCpf,
        String cpfCifrado,
        String qrAssinado,
        boolean utilizado,
        Instant utilizadoEm,
        long versao) implements Serializable {

    public Ingresso utilizar(Instant agora) {
        return new Ingresso(codigo, reservaId, showId, setorId, lugarId, tipo, hashCpf, cpfCifrado, qrAssinado,
                true, agora, versao + 1);
    }
}
