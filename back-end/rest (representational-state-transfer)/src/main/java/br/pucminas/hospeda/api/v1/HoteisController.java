package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.dto.HotelDTO;
import br.pucminas.hospeda.api.dto.Pagina;
import br.pucminas.hospeda.api.dto.TipoQuartoDTO;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.persistencia.HotelRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Optional;

/** RF03: the hotels a partner can sell, paged by cursor. */
@RestController
@RequestMapping("/v1/hoteis")
@Tag(name = "Hotéis")
class HoteisController {

    private final HotelRepository hoteis;

    HoteisController(HotelRepository hoteis) {
        this.hoteis = hoteis;
    }

    @GetMapping
    @Operation(summary = "Lista os hotéis, com paginação por cursor e filtro por cidade")
    Pagina<HotelDTO> listar(@RequestParam(required = false) String cidade,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limite,
                            @RequestParam(required = false) String cursor) {
        List<Hotel> pedidos = hoteis.listar(cidade, Pagina.decodificar(cursor), limite + 1);
        String caminho = UriComponentsBuilder.fromPath("/v1/hoteis")
                .queryParamIfPresent("cidade", Optional.ofNullable(cidade))
                .build().encode().toUriString();
        return Pagina.de(pedidos, limite, Hotel::id, HotelDTO::de, caminho);
    }

    @GetMapping("/{hotelId}")
    @Operation(summary = "Consulta um hotel")
    HotelDTO hotel(@PathVariable String hotelId) {
        return HotelDTO.de(buscar(hotelId));
    }

    @GetMapping("/{hotelId}/tipos-quarto")
    @Operation(summary = "Lista os tipos de quarto de um hotel")
    List<TipoQuartoDTO> tipos(@PathVariable String hotelId) {
        return hoteis.tipos(buscar(hotelId).id()).stream().map(TipoQuartoDTO::de).toList();
    }

    private Hotel buscar(String hotelId) {
        return hoteis.buscar(hotelId).orElseThrow(() -> new RecursoInexistente("Hotel não encontrado."));
    }
}
