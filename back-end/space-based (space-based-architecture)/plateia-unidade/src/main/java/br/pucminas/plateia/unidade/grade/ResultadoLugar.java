package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.Lugar;

import java.io.Serializable;

/** What the partition owner decided about one seat. lugar is the seat after the attempt, or null if it is unknown. */
public record ResultadoLugar(boolean sucesso, Lugar lugar) implements Serializable {

    public static ResultadoLugar ok(Lugar lugar) {
        return new ResultadoLugar(true, lugar);
    }

    public static ResultadoLugar recusado(Lugar lugar) {
        return new ResultadoLugar(false, lugar);
    }

    public boolean existe() {
        return lugar != null;
    }
}
