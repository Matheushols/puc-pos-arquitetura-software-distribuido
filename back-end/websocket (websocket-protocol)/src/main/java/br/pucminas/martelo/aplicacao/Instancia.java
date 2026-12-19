package br.pucminas.martelo.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("martelo.instancia")
public record Instancia(@DefaultValue("local") String nome) {
}
