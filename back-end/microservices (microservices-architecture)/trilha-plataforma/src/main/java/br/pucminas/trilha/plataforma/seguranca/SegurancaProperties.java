package br.pucminas.trilha.plataforma.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Section 21.3: the token is issued with the address the browser uses ({@code emissor}), but the public keys are read
 * through the internal name ({@code jwkSetUri}). {@code publico} is the audience every Trilha token carries.
 */
@ConfigurationProperties("trilha.seguranca")
public record SegurancaProperties(
        @DefaultValue("http://localhost:8180/realms/trilha") String emissor,
        @DefaultValue("http://localhost:8180/realms/trilha/protocol/openid-connect/certs") String jwkSetUri,
        @DefaultValue("trilha-api") String publico) {
}
