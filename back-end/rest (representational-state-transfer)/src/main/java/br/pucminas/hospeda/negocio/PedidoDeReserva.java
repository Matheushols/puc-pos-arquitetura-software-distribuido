package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.Hospede;

public record PedidoDeReserva(String hotelId, String tipo, Estadia estadia, int adultos, Hospede hospede) {
}
