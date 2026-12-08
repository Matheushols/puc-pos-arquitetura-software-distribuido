package br.pucminas.volta.pontaaponta;

import br.pucminas.volta.testes.InfraVolta;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * One service started in its own Spring context. All six share the classpath, so each one is told explicitly which
 * {@code application.yml} is its own.
 */
final class Servico implements AutoCloseable {

    private final ConfigurableApplicationContext contexto;
    private final RestClient http;

    private Servico(ConfigurableApplicationContext contexto) {
        this.contexto = contexto;
        this.http = RestClient.builder()
                .baseUrl("http://localhost:" + contexto.getEnvironment().getProperty("local.server.port"))
                .defaultStatusHandler(status -> true, (pedido, resposta) -> { })
                .build();
    }

    static Servico iniciar(InfraVolta infra, Class<?> aplicacao, String modulo, String banco, String usuario) {
        Map<String, String> propriedades = new HashMap<>(infra.propriedades(banco, usuario));
        propriedades.put("spring.config.location", configuracaoDe(modulo));
        propriedades.put("server.port", "0");
        // As command-line arguments, so they win over the service's own application.yml.
        String[] argumentos = propriedades.entrySet().stream()
                .map(propriedade -> "--" + propriedade.getKey() + "=" + propriedade.getValue())
                .toArray(String[]::new);
        return new Servico(new SpringApplicationBuilder(aplicacao).run(argumentos));
    }

    RestClient http() {
        return http;
    }

    <T> T bean(Class<T> tipo) {
        return contexto.getBean(tipo);
    }

    private static String configuracaoDe(String modulo) {
        try {
            for (URL url : Collections.list(Servico.class.getClassLoader().getResources("application.yml"))) {
                if (url.toString().contains(modulo)) {
                    return url.toString();
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        throw new IllegalStateException("application.yml de " + modulo + " não está no classpath");
    }

    @Override
    public void close() {
        contexto.close();
    }
}
