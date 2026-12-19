package br.pucminas.garagem.precos;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("garagem")
public record PropriedadesPrecos(Fipe fipe, Banco banco) {

    public record Fipe(String url, Duration prazo, Duration validadeDoCache) {
    }

    public record Banco(String url, Duration prazo) {
    }
}
