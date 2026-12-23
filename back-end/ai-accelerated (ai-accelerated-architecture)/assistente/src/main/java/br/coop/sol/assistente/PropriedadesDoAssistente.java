package br.coop.sol.assistente;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties("assistente")
public record PropriedadesDoAssistente(Path pastaDocumentos, int trechosPorPergunta) {
}
