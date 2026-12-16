package br.pucminas.hospeda.api.v1;

import br.pucminas.hospeda.api.dto.DisponibilidadeDTO;
import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.negocio.ServicoDisponibilidade;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HexFormat;

/**
 * RF04 and section 9.7: the most requested resource. {@code Cache-Control: private, max-age=30} and an ETag that
 * is a hash of free units and prices; with {@code If-None-Match} and nothing changed, 304 without a body.
 */
@RestController
@Tag(name = "Disponibilidade")
class DisponibilidadeController {

    private final ServicoDisponibilidade disponibilidade;
    private final ObjectMapper json;
    private final CacheControl cache;

    DisponibilidadeController(ServicoDisponibilidade disponibilidade, ObjectMapper json,
                              PropriedadesHospeda propriedades) {
        this.disponibilidade = disponibilidade;
        this.json = json;
        this.cache = CacheControl.maxAge(Duration.ofSeconds(propriedades.disponibilidade().cacheSegundos()))
                .cachePrivate();
    }

    @GetMapping("/v1/hoteis/{hotelId}/disponibilidade")
    @Operation(summary = "Consulta disponibilidade e preço de um período")
    ResponseEntity<DisponibilidadeDTO> consultar(
            @PathVariable String hotelId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate chegada,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate saida,
            @RequestParam(defaultValue = "2") @Min(1) @Max(10) int adultos,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        DisponibilidadeDTO corpo = DisponibilidadeDTO.de(
                disponibilidade.consultar(hotelId, new Estadia(chegada, saida), adultos));
        String etag = etag(corpo);
        if (Condicionais.nenhumaMudanca(ifNoneMatch, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).cacheControl(cache).eTag(etag).build();
        }
        return ResponseEntity.ok().cacheControl(cache).eTag(etag).body(corpo);
    }

    private String etag(DisponibilidadeDTO corpo) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsString(corpo)
                    .getBytes(StandardCharsets.UTF_8));
            return "\"d-" + HexFormat.of().formatHex(hash, 0, 3) + "\"";
        } catch (NoSuchAlgorithmException | JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
