package br.pucminas.trilha.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param emissor            issuer of the tokens, the address the browser uses for Keycloak
 * @param jwkSetUri          where the public keys are read, by the internal name of Keycloak
 * @param publico            audience every token must carry
 * @param limitePorMinuto    requests per minute for each user (or IP, when anonymous)
 */
@ConfigurationProperties("trilha.gateway")
public record GatewayProperties(
        @DefaultValue("http://localhost:8180/realms/trilha") String emissor,
        @DefaultValue("http://localhost:8180/realms/trilha/protocol/openid-connect/certs") String jwkSetUri,
        @DefaultValue("trilha-api") String publico,
        @DefaultValue("300") int limitePorMinuto) {
}
