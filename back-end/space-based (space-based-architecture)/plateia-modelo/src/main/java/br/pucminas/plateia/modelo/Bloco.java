package br.pucminas.plateia.modelo;

import java.io.Serializable;

/** A block of a numbered sector: rows 1..filas, seats 1..lugaresPorFila in each row. */
public record Bloco(String nome, int filas, int lugaresPorFila) implements Serializable {

    public int capacidade() {
        return filas * lugaresPorFila;
    }
}
