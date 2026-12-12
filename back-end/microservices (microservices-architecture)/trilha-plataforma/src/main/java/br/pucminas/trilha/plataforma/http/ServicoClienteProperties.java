package br.pucminas.trilha.plataforma.http;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Credentials of the confidential client used by internal calls. Only services that call others set them. */
@ConfigurationProperties("trilha.servico-cliente")
public record ServicoClienteProperties(
        String tokenUri,
        @DefaultValue("trilha-servicos") String clientId,
        String clientSecret) {
}
