package br.pucminas.trilha.aprendizado.acesso;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** Section 9.5: the call to Assinaturas is the plan B, short and protected. */
@ConfigurationProperties("trilha.assinaturas")
public record AcessoProperties(
        @DefaultValue("http://localhost:8082") String url,
        @DefaultValue("300ms") Duration tempoLimite,
        @DefaultValue("5m") Duration cachePositivo,
        @DefaultValue("30s") Duration disjuntorAberto) {
}
