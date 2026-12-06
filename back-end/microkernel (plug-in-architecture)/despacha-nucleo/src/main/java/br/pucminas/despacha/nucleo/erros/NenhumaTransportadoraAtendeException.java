package br.pucminas.despacha.nucleo.erros;

import java.util.List;

/** RN16: every plugin was asked and none offered a valid option. Carries the reason of each one (422). */
public class NenhumaTransportadoraAtendeException extends RuntimeException {

    private final List<String> motivos;

    public NenhumaTransportadoraAtendeException(List<String> motivos) {
        super(String.join("; ", motivos));
        this.motivos = List.copyOf(motivos);
    }

    public List<String> motivos() {
        return motivos;
    }
}
