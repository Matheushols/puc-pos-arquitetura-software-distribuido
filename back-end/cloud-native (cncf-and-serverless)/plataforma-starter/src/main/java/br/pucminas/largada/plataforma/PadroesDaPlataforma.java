package br.pucminas.largada.plataforma;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;

/**
 * The defaults of the paved road, added with the lowest precedence. An imported file would win over the service's
 * own application.yml; here the service and its environment always have the last word.
 */
public class PadroesDaPlataforma implements EnvironmentPostProcessor, Ordered {

    private final YamlPropertySourceLoader carregador = new YamlPropertySourceLoader();

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment ambiente, SpringApplication aplicacao) {
        if (Arrays.asList(ambiente.getActiveProfiles()).contains("kubernetes")) {
            adicionarPorUltimo(ambiente, "plataforma-kubernetes.yml");
        }
        adicionarPorUltimo(ambiente, "plataforma.yml");
    }

    private void adicionarPorUltimo(ConfigurableEnvironment ambiente, String arquivo) {
        try {
            List<PropertySource<?>> fontes = carregador.load("largada:" + arquivo, new ClassPathResource(arquivo));
            fontes.forEach(fonte -> ambiente.getPropertySources().addLast(fonte));
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    /** After the config data, so the active profiles are known. */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
