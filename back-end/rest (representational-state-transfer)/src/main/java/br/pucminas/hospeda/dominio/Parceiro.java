package br.pucminas.hospeda.dominio;

/**
 * A gateway consumer, identified by the X-Consumer-Username the gateway sends. Partners book; a hotel manages its
 * own inventory and sees every booking of it; the operation runs the administrative routes.
 */
public record Parceiro(String id, String nome, TipoConsumidor tipo, String plano, String email, String hotelId) {

    public enum TipoConsumidor { PARCEIRO, HOTEL, OPERACAO }

    public boolean ehHotel() {
        return tipo == TipoConsumidor.HOTEL;
    }

    public boolean ehOperacao() {
        return tipo == TipoConsumidor.OPERACAO;
    }

    /** RN08: a partner sees its own bookings; a hotel sees every booking made for it. */
    public boolean enxerga(Reserva reserva) {
        return ehHotel() ? reserva.hotelId().equals(hotelId) : reserva.parceiroId().equals(id);
    }
}
