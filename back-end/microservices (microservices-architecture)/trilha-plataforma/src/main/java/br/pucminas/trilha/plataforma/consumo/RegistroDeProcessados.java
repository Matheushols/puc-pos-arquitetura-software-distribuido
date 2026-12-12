package br.pucminas.trilha.plataforma.consumo;

import java.util.UUID;

/** Makes an event take effect once per consumer, even when Kafka delivers it more than once (section 9.3). */
public interface RegistroDeProcessados {

    /** @return false if the consumer had already applied the event, in which case the effect does not run */
    boolean executarUmaVez(String consumidor, UUID eventoId, Runnable efeito);
}
