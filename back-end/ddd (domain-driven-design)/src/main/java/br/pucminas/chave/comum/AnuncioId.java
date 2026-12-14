package br.pucminas.chave.comum;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

/** Identity of an Anúncio, the only way other contexts refer to it. */
@ValueObject
public record AnuncioId(UUID valor) {

    public AnuncioId {
        Objects.requireNonNull(valor, "valor");
    }

    public static AnuncioId novo() {
        return new AnuncioId(UUID.randomUUID());
    }

    @JsonCreator
    public static AnuncioId de(String texto) {
        return new AnuncioId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
