package br.pucminas.chave.locacao.dominio.proposta;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;
import java.util.UUID;

@ValueObject
public record PropostaId(UUID valor) {

    public PropostaId {
        Objects.requireNonNull(valor, "valor");
    }

    public static PropostaId novo() {
        return new PropostaId(UUID.randomUUID());
    }

    @JsonCreator
    public static PropostaId de(String texto) {
        return new PropostaId(UUID.fromString(texto));
    }

    @JsonValue
    @Override
    public String toString() {
        return valor.toString();
    }
}
