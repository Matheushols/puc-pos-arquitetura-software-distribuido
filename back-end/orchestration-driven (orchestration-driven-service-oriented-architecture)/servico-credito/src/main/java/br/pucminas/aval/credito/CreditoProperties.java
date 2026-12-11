package br.pucminas.aval.credito;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param biroUrl      base URL of the credit bureau
 * @param avisosUrl    base URL that receives the notices of this service (the analyst's decision)
 * @param segredoCpf   key of the CPF hash
 * @param chaveServico key of the internal routes, also sent with the notices
 */
@ConfigurationProperties("aval.credito")
public record CreditoProperties(String biroUrl, String avisosUrl, String segredoCpf, String chaveServico) {
}
