package br.pucminas.largada.plataforma.teste;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** The Knative broker for a test: keeps every CloudEvent it receives, answering 202 as the real one does. */
public final class BrokerSimulado implements AutoCloseable {

    public record Evento(String tipo, String id, String corpo) {
    }

    private final HttpServer servidor;
    private final List<Evento> recebidos = new CopyOnWriteArrayList<>();

    public BrokerSimulado() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
        servidor.createContext("/", troca -> {
            recebidos.add(new Evento(troca.getRequestHeaders().getFirst("ce-type"), troca.getRequestHeaders().getFirst("ce-id"),
                    new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            troca.sendResponseHeaders(202, -1);
            troca.close();
        });
        servidor.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        servidor.start();
    }

    public String url() {
        return "http://localhost:" + servidor.getAddress().getPort() + "/largada-funcoes/default";
    }

    public List<Evento> recebidos(String tipo) {
        return recebidos.stream().filter(e -> tipo.equals(e.tipo())).toList();
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
