package br.pucminas.balcao.pedidos.aplicacao;

import com.fasterxml.jackson.databind.JsonNode;

public class SemDisponivelException extends RuntimeException {

    private final String sku;
    private final transient JsonNode lojasProximas;

    SemDisponivelException(String sku, JsonNode lojasProximas) {
        super("A loja escolhida não tem a quantidade pedida.");
        this.sku = sku;
        this.lojasProximas = lojasProximas;
    }

    public String sku() {
        return sku;
    }

    public JsonNode lojasProximas() {
        return lojasProximas;
    }
}
