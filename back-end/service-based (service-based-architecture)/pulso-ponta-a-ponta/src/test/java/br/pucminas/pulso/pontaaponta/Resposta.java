package br.pucminas.pulso.pontaaponta;

import com.fasterxml.jackson.databind.JsonNode;

/** An HTTP answer of a service, with its body already parsed. */
public record Resposta(int status, JsonNode corpo) {

    public long id() {
        return corpo.get("id").asLong();
    }

    public String texto(String campo) {
        return corpo.get(campo).asText();
    }
}
