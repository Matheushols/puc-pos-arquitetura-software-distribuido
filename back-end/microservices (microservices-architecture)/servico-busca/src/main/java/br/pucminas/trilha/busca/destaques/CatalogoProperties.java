package br.pucminas.trilha.busca.destaques;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** Section 9.5: the plan B call, 500 ms and a circuit breaker. */
@ConfigurationProperties("trilha.catalogo")
public record CatalogoProperties(
        @DefaultValue("http://localhost:8081") String url,
        @DefaultValue("500ms") Duration tempoLimite) {
}
