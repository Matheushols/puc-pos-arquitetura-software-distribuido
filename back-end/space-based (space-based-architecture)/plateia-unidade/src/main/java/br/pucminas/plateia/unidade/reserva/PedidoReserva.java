package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.modelo.TipoIngresso;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** RF05 and RF06: one item per ticket. Numbered sectors name the seat; standing sectors leave it empty. */
public record PedidoReserva(
        @NotBlank String setorId,
        @NotEmpty List<@Valid Item> itens) {

    public record Item(String lugarId, @NotNull TipoIngresso tipo, @NotBlank String cpf) {
    }
}
