package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.UUID;

public record UnidadeId(UUID valor) {

    public UnidadeId {
        Objects.requireNonNull(valor, "valor");
    }

    public static UnidadeId novo() {
        return new UnidadeId(UUID.randomUUID());
    }

    public static UnidadeId de(String texto) {
        return new UnidadeId(UUID.fromString(texto));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
