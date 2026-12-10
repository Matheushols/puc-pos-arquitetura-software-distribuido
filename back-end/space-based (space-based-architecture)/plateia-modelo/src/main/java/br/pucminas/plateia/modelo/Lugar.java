package br.pucminas.plateia.modelo;

import java.io.Serializable;

/** One numbered seat, or one standing ticket after the sale. Every change raises the version. */
public record Lugar(
        String lugarId,
        String setorId,
        String fila,
        int numero,
        EstadoLugar estado,
        String reservaId,
        long versao) implements Serializable {

    public static Lugar disponivel(String lugarId, String setorId, String fila, int numero) {
        return new Lugar(lugarId, setorId, fila, numero, EstadoLugar.DISPONIVEL, null, 1);
    }

    /** Standing tickets only become seats when they are sold. */
    public static Lugar pistaVendido(String lugarId, String setorId, int numero, String reservaId) {
        return new Lugar(lugarId, setorId, null, numero, EstadoLugar.VENDIDO, reservaId, 1);
    }

    public boolean disponivel() {
        return estado == EstadoLugar.DISPONIVEL;
    }

    public boolean reservadoPor(String id) {
        return estado == EstadoLugar.RESERVADO && id.equals(reservaId);
    }

    public Lugar reservar(String id) {
        return new Lugar(lugarId, setorId, fila, numero, EstadoLugar.RESERVADO, id, versao + 1);
    }

    public Lugar liberar() {
        return new Lugar(lugarId, setorId, fila, numero, EstadoLugar.DISPONIVEL, null, versao + 1);
    }

    public Lugar vender() {
        return new Lugar(lugarId, setorId, fila, numero, EstadoLugar.VENDIDO, reservaId, versao + 1);
    }
}
