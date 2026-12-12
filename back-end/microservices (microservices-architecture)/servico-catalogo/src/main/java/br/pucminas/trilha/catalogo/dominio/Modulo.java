package br.pucminas.trilha.catalogo.dominio;

import java.util.List;

/** A module of the course, with its lessons in order. */
public record Modulo(String titulo, List<Aula> aulas) {

    public Modulo {
        aulas = aulas == null ? List.of() : List.copyOf(aulas);
    }
}
