package br.pucminas.martelo.simulador;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

record Configuracao(String modo, URI alvo, URI api, URI keycloak, String origem, int compradores, int espectadores,
                    int usuariosDeCarga, Duration duracao, Duration intervaloEntreLances) {

    static Configuracao doAmbiente(Map<String, String> ambiente) {
        return new Configuracao(
                ambiente.getOrDefault("MODO", "carga"),
                URI.create(ambiente.getOrDefault("ALVO", "ws://localhost:8080/ws")),
                URI.create(ambiente.getOrDefault("API", "http://localhost:8080")),
                URI.create(ambiente.getOrDefault("KEYCLOAK", "http://localhost:8180/realms/martelo")),
                ambiente.getOrDefault("ORIGEM", "http://localhost:8080"),
                inteiro(ambiente, "COMPRADORES", 500),
                inteiro(ambiente, "ESPECTADORES", 2500),
                inteiro(ambiente, "USUARIOS_DE_CARGA", 20),
                Duration.ofSeconds(inteiro(ambiente, "DURACAO_S", 60)),
                Duration.ofMillis(inteiro(ambiente, "INTERVALO_MS", 500)));
    }

    private static int inteiro(Map<String, String> ambiente, String nome, int padrao) {
        return Integer.parseInt(ambiente.getOrDefault(nome, Integer.toString(padrao)));
    }
}
