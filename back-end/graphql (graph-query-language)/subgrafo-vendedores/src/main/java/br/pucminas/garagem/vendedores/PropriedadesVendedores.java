package br.pucminas.garagem.vendedores;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param chaveCifraTelefone AES-256 key, in base64, of the sellers' phone numbers */
@ConfigurationProperties("garagem")
public record PropriedadesVendedores(String chaveCifraTelefone) {
}
