package br.pucminas.chave.financeiro.dominio;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

@ValueObject
public record RepasseId(UUID valor) {

    public RepasseId {
        Objects.requireNonNull(valor, "valor");
    }

    public static RepasseId novo() {
        return new RepasseId(UUID.randomUUID());
    }

    @JsonCreator
    public static RepasseId de(String texto) {
        return new RepasseId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
