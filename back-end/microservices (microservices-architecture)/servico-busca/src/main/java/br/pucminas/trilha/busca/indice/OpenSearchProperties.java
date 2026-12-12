package br.pucminas.trilha.busca.indice;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("trilha.opensearch")
public record OpenSearchProperties(
        @DefaultValue("http://localhost:9200") String url,
        @DefaultValue("cursos") String indice,
        @DefaultValue("1s") Duration tempoLimite) {
}
