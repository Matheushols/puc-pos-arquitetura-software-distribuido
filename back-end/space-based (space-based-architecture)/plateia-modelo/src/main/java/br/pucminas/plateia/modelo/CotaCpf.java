package br.pucminas.plateia.modelo;

import java.io.Serializable;

/** RN09: tickets held by one CPF (active reservations plus purchases). Only the keyed hash is kept. */
public record CotaCpf(String hashCpf, int ingressos) implements Serializable {

    public static final int LIMITE = 4;

    public boolean cabe(int quantidade) {
        return ingressos + quantidade <= LIMITE;
    }

    public CotaCpf somar(int quantidade) {
        return new CotaCpf(hashCpf, ingressos + quantidade);
    }
}
