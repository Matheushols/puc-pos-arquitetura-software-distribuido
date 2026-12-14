package br.pucminas.chave.vistorias.dominio;

import org.jmolecules.ddd.annotation.ValueObject;

import java.util.Objects;

@ValueObject
public record ItemVistoriado(String nome, EstadoItem estado, String observacao) {

    public ItemVistoriado {
        Objects.requireNonNull(nome, "nome");
        Objects.requireNonNull(estado, "estado");
    }
}
