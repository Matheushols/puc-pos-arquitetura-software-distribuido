package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.dto.CancelamentoDTO;
import br.pucminas.hospeda.api.dto.PedidoCancelamentoDTO;
import br.pucminas.hospeda.api.dto.ReservaDTO;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.negocio.ServicoReserva;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Section 9.2: cancelling is creating the cancellation resource, not a verb in the URI. */
@RestController
@RequestMapping("/v1/reservas/{codigo}/cancelamento")
@Tag(name = "Reservas")
class CancelamentoController {

    private final ServicoReserva reservas;

    CancelamentoController(ServicoReserva reservas) {
        this.reservas = reservas;
    }

    @PostMapping
    @Operation(summary = "Cancela a reserva (RN06)", parameters = @Parameter(name = "Idempotency-Key",
            required = true, in = ParameterIn.HEADER, description = "UUID gerado pelo parceiro"))
    ResponseEntity<CancelamentoDTO> cancelar(Parceiro parceiro, @PathVariable String codigo,
                                             @Valid @RequestBody(required = false) PedidoCancelamentoDTO pedido) {
        Reserva reserva = reservas.cancelar(parceiro, codigo, pedido == null ? null : pedido.motivo());
        return ResponseEntity.created(URI.create(ReservaDTO.caminho(codigo) + "/cancelamento"))
                .body(CancelamentoDTO.de(reserva.codigo(), reserva.cancelamento()));
    }

    @GetMapping
    @Operation(summary = "Consulta o cancelamento de uma reserva")
    CancelamentoDTO consultar(Parceiro parceiro, @PathVariable String codigo) {
        Reserva reserva = reservas.buscar(parceiro, codigo);
        if (reserva.cancelamento() == null) {
            throw new RecursoInexistente("Esta reserva não foi cancelada.");
        }
        return CancelamentoDTO.de(reserva.codigo(), reserva.cancelamento());
    }
}
