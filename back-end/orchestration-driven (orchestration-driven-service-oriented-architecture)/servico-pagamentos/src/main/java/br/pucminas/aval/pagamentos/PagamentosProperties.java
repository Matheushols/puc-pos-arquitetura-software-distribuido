package br.pucminas.aval.pagamentos;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param pixUrl       base URL of the PIX provider
 * @param segredoCifra key of the encryption of the destination keys
 */
@ConfigurationProperties("aval.pagamentos")
public record PagamentosProperties(String pixUrl, String segredoCifra) {
}
