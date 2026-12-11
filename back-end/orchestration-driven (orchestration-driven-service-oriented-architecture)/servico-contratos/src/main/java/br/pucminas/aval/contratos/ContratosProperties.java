package br.pucminas.aval.contratos;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param assinaturaUrl     base URL of the e-signature provider
 * @param segredoCallback   key of the HMAC the provider signs its callbacks with
 * @param avisosUrl         base URL that receives the notices of this service (signature completed)
 * @param chaveServico      key of the internal routes, also sent with the notices
 */
@ConfigurationProperties("aval.contratos")
public record ContratosProperties(String assinaturaUrl, String segredoCallback, String avisosUrl, String chaveServico) {
}
