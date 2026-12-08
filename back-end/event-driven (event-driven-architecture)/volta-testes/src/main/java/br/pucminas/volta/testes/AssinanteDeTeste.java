package br.pucminas.volta.testes;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Answers {@code POST /interno/eventos} like any service would, and keeps every event it received. */
final class AssinanteDeTeste {

    private final HttpServer servidor;
    private final List<String> recebidos = new CopyOnWriteArrayList<>();

    private AssinanteDeTeste(HttpServer servidor) {
        this.servidor = servidor;
    }

    static AssinanteDeTeste iniciar() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            AssinanteDeTeste assinante = new AssinanteDeTeste(servidor);
            servidor.createContext("/interno/eventos", troca -> {
                assinante.recebidos.add(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                troca.sendResponseHeaders(204, -1);
                troca.close();
            });
            servidor.start();
            return assinante;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    String url() {
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    List<String> recebidos() {
        return recebidos;
    }
}
