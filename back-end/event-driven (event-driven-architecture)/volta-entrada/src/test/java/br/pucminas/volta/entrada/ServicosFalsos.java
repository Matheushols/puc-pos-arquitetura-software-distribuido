package br.pucminas.volta.entrada;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** One fake backend per service, answering with its name, the path and the key it received. */
final class ServicosFalsos {

    private static final Map<String, HttpServer> SERVIDORES = new ConcurrentHashMap<>();

    private ServicosFalsos() {
    }

    static String url(String servico) {
        HttpServer servidor = SERVIDORES.computeIfAbsent(servico, ServicosFalsos::iniciar);
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    private static HttpServer iniciar(String servico) {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            servidor.createContext("/", troca -> {
                String corpo = """
                        {"servico":"%s","caminho":"%s","chave":"%s"}""".formatted(servico,
                        troca.getRequestURI().getPath(), troca.getRequestHeaders().getFirst("X-Api-Key"));
                byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().set("Content-Type", "application/json");
                troca.sendResponseHeaders(200, bytes.length);
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(bytes);
                }
            });
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
