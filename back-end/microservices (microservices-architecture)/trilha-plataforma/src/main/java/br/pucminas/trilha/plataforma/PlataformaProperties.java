package br.pucminas.trilha.plataforma;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;

/** The {@code trilha.*} settings shared by every Java service. */
@ConfigurationProperties("trilha")
public record PlataformaProperties(@DefaultValue Outbox outbox, @DefaultValue Consumidor consumidor) {

    /**
     * @param intervaloMs        how often the relay reads the outbox
     * @param lote               how many events one relay round publishes at most
     * @param relayAutomatico    false only in tests that want to decide when the relay runs
     * @param retencaoPublicados how long published rows stay in the outbox
     */
    public record Outbox(@DefaultValue("200") long intervaloMs,
                         @DefaultValue("200") int lote,
                         @DefaultValue("true") boolean relayAutomatico,
                         @DefaultValue("7d") Duration retencaoPublicados) {
    }

    /** @param tentativas waits between the retries of an event that failed with a temporary error */
    public record Consumidor(@DefaultValue({"1s", "5s", "30s"}) List<Duration> tentativas) {
    }
}
