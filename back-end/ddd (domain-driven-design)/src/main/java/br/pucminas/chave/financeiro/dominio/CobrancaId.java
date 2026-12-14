package br.pucminas.chave.financeiro.dominio;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

@ValueObject
public record CobrancaId(UUID valor) {

    public CobrancaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static CobrancaId novo() {
        return new CobrancaId(UUID.randomUUID());
    }

    @JsonCreator
    public static CobrancaId de(String texto) {
        return new CobrancaId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
