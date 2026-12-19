package br.pucminas.martelo.dominio;

import java.util.UUID;

public record Comprador(UUID id, UUID usuarioId, String nome, String cidadeUf) {

    public Participante participante() {
        return new Participante(id, usuarioId, apelido(nome, cidadeUf));
    }

    /** The public channel only shows the first name and the city. */
    public static String apelido(String nome, String cidadeUf) {
        return nome.strip().split("\\s+")[0] + " · " + cidadeUf;
    }
}
