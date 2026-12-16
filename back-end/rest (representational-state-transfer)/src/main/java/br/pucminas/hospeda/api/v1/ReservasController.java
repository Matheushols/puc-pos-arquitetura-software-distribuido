package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.dto.NovaReservaDTO;
import br.pucminas.hospeda.api.dto.Pagina;
import br.pucminas.hospeda.api.dto.ReservaDTO;
import br.pucminas.hospeda.dominio.ForaDoEscopo;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.negocio.ServicoReserva;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.function.UnaryOperator;

/**
 * RF05 and RF06. Creation is idempotent through {@code Idempotency-Key} (handled by the filter, section 9.4);
 * changes need {@code If-Match} (section 9.5). Each partner only sees its own bookings, and a hotel sees all of
 * its hotel's (RN08).
 */
@RestController
@RequestMapping("/v1/reservas")
@Tag(name = "Reservas")
class ReservasController {

    private final ServicoReserva reservas;

    ReservasController(ServicoReserva reservas) {
        this.reservas = reservas;
    }

    @PostMapping
    @Operation(summary = "Cria uma reserva", parameters = @Parameter(name = "Idempotency-Key", required = true,
            in = ParameterIn.HEADER, description = "UUID gerado pelo parceiro, o mesmo em todas as tentativas"))
    ResponseEntity<ReservaDTO> criar(Parceiro parceiro, @Valid @RequestBody NovaReservaDTO pedido) {
        if (parceiro.ehHotel() || parceiro.ehOperacao()) {
            throw new ForaDoEscopo("Só parceiros de venda criam reservas pela API.");
        }
        Reserva reserva = reservas.criar(parceiro, pedido.paraPedido());
        return ResponseEntity.created(URI.create(ReservaDTO.caminho(reserva.codigo())))
                .eTag(ReservaDTO.etag(reserva))
                .body(representar(reserva));
    }

    @GetMapping
    @Operation(summary = "Lista as reservas do parceiro (ou do hotel), com paginação por cursor")
    Pagina<ReservaDTO> listar(Parceiro parceiro,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limite,
                              @RequestParam(required = false) String cursor) {
        return Pagina.de(reservas.listar(parceiro, Pagina.decodificar(cursor), limite + 1), limite,
                Reserva::codigo, this::representar, "/v1/reservas");
    }

    @GetMapping("/{codigo}")
    @Operation(summary = "Consulta uma reserva")
    ResponseEntity<ReservaDTO> consultar(Parceiro parceiro, @PathVariable String codigo) {
        Reserva reserva = reservas.buscar(parceiro, codigo);
        return ResponseEntity.ok().eTag(ReservaDTO.etag(reserva)).body(representar(reserva));
    }

    @PatchMapping(value = "/{codigo}", consumes = {"application/merge-patch+json", "application/json"})
    @Operation(summary = "Altera os dados do hóspede (JSON Merge Patch), com If-Match")
    ResponseEntity<ReservaDTO> alterar(Parceiro parceiro, @PathVariable String codigo,
                                       @RequestHeader(value = HttpHeaders.IF_MATCH, required = false)
                                       String ifMatch,
                                       @RequestBody JsonNode corpo) {
        Reserva atual = reservas.buscar(parceiro, codigo);
        long versao = Condicionais.versaoDoIfMatch(ifMatch, atual);
        UnaryOperator<Hospede> alteracao = AlteracaoDeReserva.ler(corpo);
        Reserva alterada = reservas.alterarHospede(parceiro, codigo, versao, alteracao);
        return ResponseEntity.ok().eTag(ReservaDTO.etag(alterada)).body(representar(alterada));
    }

    private ReservaDTO representar(Reserva reserva) {
        return ReservaDTO.de(reserva, reserva.podeSerCancelada() ? reservas.cancelamentoGratisAte(reserva) : null);
    }
}
