package br.pucminas.chave.arquitetura.fixtures;

import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

/** T22 fixture: an entity that is not an aggregate root. */
@Entity
public class EntidadeSolta {

    @Identity
    private final String id;

    public EntidadeSolta(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
