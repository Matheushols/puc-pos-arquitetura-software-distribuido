package br.pucminas.chave.vistorias.dominio;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

@ValueObject
public record VistoriaId(UUID valor) {

    public VistoriaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static VistoriaId novo() {
        return new VistoriaId(UUID.randomUUID());
    }

    @JsonCreator
    public static VistoriaId de(String texto) {
        return new VistoriaId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
