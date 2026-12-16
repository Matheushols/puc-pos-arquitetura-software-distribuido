package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.UUID;

public record ReservaId(UUID valor) {

    public ReservaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static ReservaId novo() {
        return new ReservaId(UUID.randomUUID());
    }

    public static ReservaId de(String texto) {
        return new ReservaId(UUID.fromString(texto));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
