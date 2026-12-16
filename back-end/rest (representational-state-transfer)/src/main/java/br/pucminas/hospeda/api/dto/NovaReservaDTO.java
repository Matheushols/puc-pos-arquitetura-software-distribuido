package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.negocio.PedidoDeReserva;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record NovaReservaDTO(
        @NotBlank String hotelId,
        @NotBlank String tipo,
        @NotNull LocalDate chegada,
        @NotNull LocalDate saida,
        @NotNull @Min(1) @Max(10) Integer adultos,
        @NotNull @Valid HospedeDTO hospede) {

    public PedidoDeReserva paraPedido() {
        return new PedidoDeReserva(hotelId, tipo, new Estadia(chegada, saida), adultos, hospede.paraDominio());
    }
}
