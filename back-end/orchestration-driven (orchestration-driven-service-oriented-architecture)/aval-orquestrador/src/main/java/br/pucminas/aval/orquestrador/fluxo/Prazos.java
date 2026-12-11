package br.pucminas.aval.orquestrador.fluxo;

import java.time.Duration;

/** The waits of the flow (RN07, RN11, RN14, RN15). The Docker profile shortens them for the walkthrough. */
public record Prazos(Duration analiseManual, Duration aceiteOferta, Duration assinatura, Duration novaChavePix) {

    public static final Prazos PADRAO = new Prazos(Duration.ofHours(24), Duration.ofHours(72), Duration.ofHours(48),
            Duration.ofHours(24));
}
