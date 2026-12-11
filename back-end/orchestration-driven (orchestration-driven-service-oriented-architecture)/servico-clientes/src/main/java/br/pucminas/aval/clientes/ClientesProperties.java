package br.pucminas.aval.clientes;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param identidadeUrl base URL of the identity provider
 * @param segredoCpf    key of the CPF hash
 * @param segredoCifra  key of the encryption of CPF and documents
 */
@ConfigurationProperties("aval.clientes")
public record ClientesProperties(String identidadeUrl, String segredoCpf, String segredoCifra) {
}
