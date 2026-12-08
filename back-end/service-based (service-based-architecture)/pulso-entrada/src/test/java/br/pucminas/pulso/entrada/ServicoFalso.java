package br.pucminas.pulso.entrada;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** A backend that answers 200 with the path and the identity headers it received, so tests see what the gateway sent. */
final class ServicoFalso {

    private static HttpServer servidor;

    private ServicoFalso() {
    }

    static synchronized String url() {
        if (servidor == null) {
            try {
                servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            servidor.createContext("/", troca -> {
                var cabecalhos = troca.getRequestHeaders();
                String corpo = """
                        {"caminho":"%s","cliente":"%s","catraca":"%s","chave":"%s"}""".formatted(
                        troca.getRequestURI().getPath(), cabecalhos.getFirst("X-Pulso-Cliente"),
                        cabecalhos.getFirst("X-Pulso-Catraca"), cabecalhos.getFirst("X-Api-Key"));
                byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().set("Content-Type", "application/json");
                troca.sendResponseHeaders(200, bytes.length);
                try (OutputStream saida = troca.getResponseBody()) {
                    saida.write(bytes);
                }
            });
            servidor.start();
        }
        return "http://localhost:" + servidor.getAddress().getPort();
    }
}
