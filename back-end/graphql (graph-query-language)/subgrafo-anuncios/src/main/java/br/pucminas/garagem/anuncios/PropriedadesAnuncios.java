package br.pucminas.garagem.anuncios;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param chaveCifraPlaca AES-256 key, in base64, of the license plates */
@ConfigurationProperties("garagem")
public record PropriedadesAnuncios(String chaveCifraPlaca) {
}
