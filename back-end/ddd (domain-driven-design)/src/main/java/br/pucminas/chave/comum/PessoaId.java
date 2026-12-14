package br.pucminas.chave.comum;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

/** A person: owner, tenant, guarantor or staff. Events carry it instead of the CPF. */
@ValueObject
public record PessoaId(UUID valor) {

    public PessoaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static PessoaId novo() {
        return new PessoaId(UUID.randomUUID());
    }

    @JsonCreator
    public static PessoaId de(String texto) {
        return new PessoaId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
