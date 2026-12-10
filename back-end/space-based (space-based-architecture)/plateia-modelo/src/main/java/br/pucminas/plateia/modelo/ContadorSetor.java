package br.pucminas.plateia.modelo;

import java.io.Serializable;

/** Per sector counts, so the availability map never scans seats. */
public record ContadorSetor(String setorId, int disponiveis, int reservados, int vendidos) implements Serializable {

    public static ContadorSetor inicial(String setorId, int capacidade) {
        return new ContadorSetor(setorId, capacidade, 0, 0);
    }

    public ContadorSetor reservar(int quantidade) {
        return new ContadorSetor(setorId, disponiveis - quantidade, reservados + quantidade, vendidos);
    }

    public ContadorSetor liberar(int quantidade) {
        return new ContadorSetor(setorId, disponiveis + quantidade, reservados - quantidade, vendidos);
    }

    public ContadorSetor vender(int quantidade) {
        return new ContadorSetor(setorId, disponiveis, reservados - quantidade, vendidos + quantidade);
    }
}
