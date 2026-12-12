package br.pucminas.trilha.aprendizado.api;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Stands in for Assinaturas in the test of section 9.5: answers, refuses, or is too slow (T16, T17). */
final class AssinaturasFalsas implements AutoCloseable {

    private final HttpServer servidor;
    private final Set<String> comAcesso = ConcurrentHashMap.newKeySet();
    private volatile boolean lento;

    AssinaturasFalsas() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        servidor.createContext("/api/v1/acessos", troca -> {
            String consulta = troca.getRequestURI().getQuery();
            if (lento) {
                dormir();
            }
            boolean acesso = comAcesso.stream().anyMatch(consulta::contains);
            String corpo = acesso
                    ? "{\"acesso\":true,\"origem\":\"COMPRA\",\"referenciaId\":\"" + UUID.randomUUID() + "\"}"
                    : "{\"acesso\":false,\"origem\":null,\"referenciaId\":null}";
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().set("Content-Type", "application/json");
            troca.sendResponseHeaders(200, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        });
        servidor.start();
    }

    String url() {
        return "http://localhost:" + servidor.getAddress().getPort();
    }

    void darAcesso(String alunoId) {
        comAcesso.add("alunoId=" + alunoId);
    }

    void ficarLento(boolean lento) {
        this.lento = lento;
    }

    private static void dormir() {
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        servidor.stop(0);
    }
}
