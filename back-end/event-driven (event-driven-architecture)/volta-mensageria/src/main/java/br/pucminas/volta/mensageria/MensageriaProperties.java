package br.pucminas.volta.mensageria;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The {@code volta.*} settings of the version without a broker.
 *
 * @param assinantes base URL of every service that reacts to a topic, called in this order
 */
@ConfigurationProperties("volta")
public record MensageriaProperties(Map<String, List<String>> assinantes, @DefaultValue Entrega entrega) {

    public MensageriaProperties {
        assinantes = assinantes == null ? Map.of() : Map.copyOf(assinantes);
    }

    /**
     * @param esperaConexao how long to wait for a subscriber to accept the connection
     * @param espera        how long to wait for its answer, which includes the reactions it triggers in turn
     */
    public record Entrega(@DefaultValue("2s") Duration esperaConexao, @DefaultValue("30s") Duration espera) {
    }
}
