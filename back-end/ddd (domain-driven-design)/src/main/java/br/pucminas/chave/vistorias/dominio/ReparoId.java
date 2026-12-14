package br.pucminas.chave.vistorias.dominio;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

@ValueObject
public record ReparoId(UUID valor) {

    public ReparoId {
        Objects.requireNonNull(valor, "valor");
    }

    public static ReparoId novo() {
        return new ReparoId(UUID.randomUUID());
    }

    @JsonCreator
    public static ReparoId de(String texto) {
        return new ReparoId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
