package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.UUID;

public record DespesaId(UUID valor) {

    public DespesaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static DespesaId novo() {
        return new DespesaId(UUID.randomUUID());
    }

    public static DespesaId de(String texto) {
        return new DespesaId(UUID.fromString(texto));
    }

    @Override
    public String toString() {
        return valor.toString();
    }
}
