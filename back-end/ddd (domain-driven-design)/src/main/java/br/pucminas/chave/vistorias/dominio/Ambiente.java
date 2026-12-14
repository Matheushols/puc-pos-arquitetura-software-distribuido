package br.pucminas.chave.vistorias.dominio;

import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** A room of the home, identified by its name inside the inspection. */
@Entity
public record Ambiente(@Identity String nome, List<ItemVistoriado> itens) {

    public Ambiente {
        Objects.requireNonNull(nome, "nome");
        itens = List.copyOf(itens);
    }

    public Optional<ItemVistoriado> item(String nomeDoItem) {
        return itens.stream().filter(i -> i.nome().equalsIgnoreCase(nomeDoItem)).findFirst();
    }
}
