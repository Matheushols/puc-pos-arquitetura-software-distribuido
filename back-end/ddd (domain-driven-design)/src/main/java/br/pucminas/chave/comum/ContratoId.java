package br.pucminas.chave.comum;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

/** Identity of a lease. Financeiro and Vistorias refer to the lease only through it. */
@ValueObject
public record ContratoId(UUID valor) {

    public ContratoId {
        Objects.requireNonNull(valor, "valor");
    }

    public static ContratoId novo() {
        return new ContratoId(UUID.randomUUID());
    }

    @JsonCreator
    public static ContratoId de(String texto) {
        return new ContratoId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
