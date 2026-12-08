package br.pucminas.volta.pontaaponta;

import br.pucminas.volta.testes.InfraVolta;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * One service started in its own Spring context. All six share the classpath, so each one is told explicitly which
 * {@code application.yml} is its own, and on which port the others answer (they call each other directly).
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

    static Servico iniciar(InfraVolta infra, Class<?> aplicacao, String modulo, String banco, String usuario,
                           int porta, Map<String, String> enderecos) {
        Map<String, String> propriedades = new HashMap<>(infra.propriedades(banco, usuario));
        propriedades.putAll(enderecos);
        propriedades.put("spring.config.location", configuracaoDe(modulo));
        propriedades.put("server.port", String.valueOf(porta));
        // As command-line arguments, so they win over the service's own application.yml.
        String[] argumentos = propriedades.entrySet().stream()
                .map(propriedade -> "--" + propriedade.getKey() + "=" + propriedade.getValue())
                .toArray(String[]::new);
        return new Servico(new SpringApplicationBuilder(aplicacao).run(argumentos));
    }

    /** Free ports for every service, known before any of them starts. */
    static Map<String, Integer> portasLivres(String... servicos) {
        Map<String, Integer> portas = new HashMap<>();
        for (String servico : servicos) {
            try (ServerSocket socket = new ServerSocket(0)) {
                portas.put(servico, socket.getLocalPort());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return portas;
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
