package br.pucminas.hospeda.api.gestao;

import br.pucminas.hospeda.api.dto.HotelDTO;
import br.pucminas.hospeda.api.dto.ReservaDTO;
import br.pucminas.hospeda.api.dto.TipoQuartoDTO;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.RegraMinimoNoites;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.dominio.TipoQuarto;
import br.pucminas.hospeda.negocio.ServicoGestao;
import br.pucminas.hospeda.negocio.ServicoReserva;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * RF01 and RF02, {@code /v1/gestao}: in the gateway only the hotel consumers pass (section 19, API5); here each
 * hotel only reaches its own data. The bookings themselves are read and changed through {@code /v1/reservas},
 * where a hotel sees all of its hotel's bookings (RN08).
 */
@RestController
@RequestMapping("/v1/gestao")
@Tag(name = "Gestão do hotel")
class GestaoController {

    private final ServicoGestao gestao;
    private final ServicoReserva reservas;

    GestaoController(ServicoGestao gestao, ServicoReserva reservas) {
        this.gestao = gestao;
        this.reservas = reservas;
    }

    record DadosHotel(@NotBlank @Size(max = 120) String nome, @NotBlank @Size(max = 80) String cidade,
                      @NotBlank @Pattern(regexp = "[A-Z]{2}") String uf, @NotBlank String fuso,
                      @NotNull @DecimalMin("0") @DecimalMax("30") BigDecimal taxaServicoPct,
                      @NotNull @Min(0) @Max(60) Integer diasCancelamentoGratis) {
    }

    record DadosTipo(@NotBlank @Size(max = 80) String nome, @NotNull @Min(1) @Max(10) Integer capacidadeAdultos,
                     @NotNull @Min(0) @Max(999) Integer quantidade) {
    }

    record Tarifas(@NotNull LocalDate de, @NotNull LocalDate ate,
                   @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 8, fraction = 2)
                   BigDecimal valor) {
    }

    record Vendas(@NotNull LocalDate de, @NotNull LocalDate ate, @NotNull Boolean fechadas) {
    }

    record NovaRegra(@NotNull LocalDate inicio, @NotNull LocalDate fim, @NotNull @Min(2) @Max(30) Integer minimo) {
    }

    @GetMapping("/hoteis/{hotelId}")
    @Operation(summary = "Consulta o próprio hotel")
    HotelDTO hotel(Parceiro hotel, @PathVariable String hotelId) {
        return HotelDTO.de(gestao.hotelDe(hotel, hotelId));
    }

    @PutMapping("/hoteis/{hotelId}")
    @Operation(summary = "Atualiza os dados do hotel")
    HotelDTO atualizar(Parceiro hotel, @PathVariable String hotelId, @Valid @RequestBody DadosHotel dados) {
        return HotelDTO.de(gestao.atualizarHotel(hotel, new Hotel(hotelId, dados.nome(), dados.cidade(), dados.uf(),
                fuso(dados.fuso()), dados.taxaServicoPct(), dados.diasCancelamentoGratis())));
    }

    @GetMapping("/hoteis/{hotelId}/tipos-quarto")
    @Operation(summary = "Lista os tipos de quarto, com a quantidade de cada um")
    List<TipoQuartoDTO> tipos(Parceiro hotel, @PathVariable String hotelId) {
        return gestao.tipos(hotel, hotelId).stream().map(TipoQuartoDTO::de).toList();
    }

    @PutMapping("/hoteis/{hotelId}/tipos-quarto/{codigo}")
    @Operation(summary = "Cria ou altera um tipo de quarto e a quantidade de unidades (RF01)")
    TipoQuartoDTO salvarTipo(Parceiro hotel, @PathVariable String hotelId,
                             @PathVariable @Pattern(regexp = "[A-Z0-9]{2,10}") String codigo,
                             @Valid @RequestBody DadosTipo dados) {
        return TipoQuartoDTO.de(gestao.salvarTipo(hotel, new TipoQuarto(hotelId, codigo, dados.nome(),
                dados.capacidadeAdultos(), dados.quantidade())));
    }

    @PutMapping("/hoteis/{hotelId}/tipos-quarto/{codigo}/tarifas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Define a tarifa de um período, noite a noite (RF02)")
    void tarifas(Parceiro hotel, @PathVariable String hotelId, @PathVariable String codigo,
                 @Valid @RequestBody Tarifas tarifas) {
        gestao.definirTarifa(hotel, hotelId, codigo, tarifas.de(), tarifas.ate(), tarifas.valor());
    }

    @PutMapping("/hoteis/{hotelId}/tipos-quarto/{codigo}/vendas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Fecha ou reabre as vendas de um período (RF02)")
    void vendas(Parceiro hotel, @PathVariable String hotelId, @PathVariable String codigo,
                @Valid @RequestBody Vendas vendas) {
        gestao.definirVendas(hotel, hotelId, codigo, vendas.de(), vendas.ate(), vendas.fechadas());
    }

    @GetMapping("/hoteis/{hotelId}/regras-minimo-noites")
    @Operation(summary = "Lista as regras de mínimo de noites (RN04)")
    List<RegraMinimoNoites> regras(Parceiro hotel, @PathVariable String hotelId) {
        return gestao.regras(hotel, hotelId);
    }

    @PostMapping("/hoteis/{hotelId}/regras-minimo-noites")
    @Operation(summary = "Cria uma regra de mínimo de noites (RN04)")
    ResponseEntity<RegraMinimoNoites> criarRegra(Parceiro hotel, @PathVariable String hotelId,
                                                 @Valid @RequestBody NovaRegra regra) {
        RegraMinimoNoites criada = gestao.criarRegra(hotel, hotelId, regra.inicio(), regra.fim(), regra.minimo());
        return ResponseEntity.created(URI.create("/v1/gestao/hoteis/%s/regras-minimo-noites/%d"
                .formatted(hotelId, criada.id()))).body(criada);
    }

    @DeleteMapping("/hoteis/{hotelId}/regras-minimo-noites/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove uma regra de mínimo de noites")
    void removerRegra(Parceiro hotel, @PathVariable String hotelId, @PathVariable long id) {
        gestao.removerRegra(hotel, hotelId, id);
    }

    @PostMapping("/reservas/{codigo}/check-in")
    @Operation(summary = "Registra a chegada do hóspede")
    ResponseEntity<ReservaDTO> checkIn(Parceiro hotel, @PathVariable String codigo) {
        exigirHotel(hotel);
        return representar(reservas.registrarCheckIn(hotel, codigo));
    }

    @PostMapping("/reservas/{codigo}/check-out")
    @Operation(summary = "Registra a saída do hóspede")
    ResponseEntity<ReservaDTO> checkOut(Parceiro hotel, @PathVariable String codigo) {
        exigirHotel(hotel);
        return representar(reservas.registrarCheckOut(hotel, codigo));
    }

    private void exigirHotel(Parceiro consumidor) {
        gestao.hotelDe(consumidor, consumidor.hotelId() == null ? "" : consumidor.hotelId());
    }

    private static ResponseEntity<ReservaDTO> representar(Reserva reserva) {
        return ResponseEntity.ok().eTag(ReservaDTO.etag(reserva)).body(ReservaDTO.de(reserva, null));
    }

    private static ZoneId fuso(String fuso) {
        try {
            return ZoneId.of(fuso);
        } catch (DateTimeException e) {
            throw new br.pucminas.hospeda.dominio.RequisicaoInvalida("Fuso horário desconhecido: " + fuso + ".");
        }
    }
}
