package br.pucminas.garagem.interacoes.dominio;

import java.time.Instant;
import java.util.UUID;

public record Pergunta(UUID id, UUID anuncioId, UUID compradorId, String texto, String resposta, Instant criadaEm) {

    public Pergunta respondida(String novaResposta) {
        return new Pergunta(id, anuncioId, compradorId, texto, novaResposta, criadaEm);
    }
}
