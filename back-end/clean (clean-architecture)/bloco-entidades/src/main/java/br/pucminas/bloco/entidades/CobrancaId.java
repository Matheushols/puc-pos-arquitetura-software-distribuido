package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.UUID;

public record CobrancaId(UUID valor) {

    public CobrancaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static CobrancaId novo() {
        return new CobrancaId(UUID.randomUUID());
    }

    public static CobrancaId de(String texto) {
        return new CobrancaId(UUID.fromString(texto));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
