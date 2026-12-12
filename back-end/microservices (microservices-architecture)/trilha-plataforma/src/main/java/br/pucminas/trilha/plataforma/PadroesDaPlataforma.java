package br.pucminas.trilha.plataforma;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Adds the settings shared by every service with the lowest priority: Kafka with acks=all and an idempotent
 * producer, manual commits, the token issuer, metrics for Prometheus. A service's own application.yml still wins.
 */
public class PadroesDaPlataforma implements EnvironmentPostProcessor {

    private static final String ARQUIVO = "trilha-padroes.yml";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment ambiente, SpringApplication aplicacao) {
        try {
            for (PropertySource<?> fonte : new YamlPropertySourceLoader().load(ARQUIVO, new ClassPathResource(ARQUIVO))) {
                ambiente.getPropertySources().addLast(fonte);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível ler " + ARQUIVO, e);
        }
    }
}
