package br.pucminas.hospeda.api.publico;

import br.pucminas.hospeda.api.dto.TipoQuartoDTO;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.persistencia.HotelRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/**
 * Section 6.1, open API: showcase data with no price and no key, cacheable by anyone. The gateway applies a low
 * limit per IP address on this route.
 */
@RestController
@Tag(name = "Pública")
class PublicoController {

    record Vitrine(String id, String nome, String cidade, String uf, List<TipoQuartoDTO> tiposQuarto) {
    }

    private final HotelRepository hoteis;

    PublicoController(HotelRepository hoteis) {
        this.hoteis = hoteis;
    }

    @GetMapping("/v1/publico/hoteis/{hotelId}")
    @Operation(summary = "Dados de vitrine de um hotel, sem preço e sem chave")
    ResponseEntity<Vitrine> hotel(@PathVariable String hotelId) {
        Hotel hotel = hoteis.buscar(hotelId).orElseThrow(() -> new RecursoInexistente("Hotel não encontrado."));
        Vitrine vitrine = new Vitrine(hotel.id(), hotel.nome(), hotel.cidade(), hotel.uf(),
                hoteis.tipos(hotelId).stream().map(TipoQuartoDTO::vitrine).toList());
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic())
                .body(vitrine);
    }
}
