package br.pucminas.martelo.simulador;

import java.net.http.HttpClient;
import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

/** Registers an auction of its own by REST, so the simulator can run as many times as needed. */
final class Cenario {

    static final int LOTE = 14;
    private static final String OPERADOR = "operador";

    final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    final ApiMartelo api;
    private final Configuracao configuracao;
    String leilao;

    Cenario(Configuracao configuracao) {
        this.configuracao = configuracao;
        this.api = new ApiMartelo(http, configuracao);
    }

    void cadastrar(String nome, int duracaoS) {
        leilao = api.postar("/api/leiloes", OPERADOR, Map.of("nome", nome, "inicio", Instant.now().toString()))
                .path("codigo").asText();
        api.postar("/api/leiloes/" + leilao + "/lotes", OPERADOR, Map.of("numero", LOTE, "descricao",
                "30 novilhas nelore, 18 a 20 meses", "quantidadeCabecas", 30, "lanceInicial", "2800.00",
                "incremento", "50.00", "duracaoS", duracaoS));
    }

    void habilitar(String usuario, String cidadeUf, String limite) {
        JsonNode pedido = api.postar("/api/leiloes/" + leilao + "/habilitacoes", usuario,
                Map.of("documento", "12345678901", "cidadeUf", cidadeUf));
        api.alterar("/api/leiloes/" + leilao + "/habilitacoes/" + pedido.path("compradorId").asText() + "/aprovacao",
                OPERADOR, Map.of("limiteCredito", limite));
    }

    ClienteVirtual cliente(String usuario, Relatorio relatorio, java.util.function.Consumer<JsonNode> aoReceber) {
        return new ClienteVirtual(usuario, leilao, http, api, configuracao, relatorio, aoReceber);
    }

    JsonNode eventos() {
        return api.ler("/api/leiloes/" + leilao + "/lotes/" + LOTE + "/eventos", OPERADOR);
    }

    JsonNode lances() {
        return api.ler("/api/leiloes/" + leilao + "/lotes/" + LOTE + "/lances", OPERADOR);
    }

    JsonNode arremates() {
        return api.ler("/api/leiloes/" + leilao + "/arremates", OPERADOR);
    }
}
