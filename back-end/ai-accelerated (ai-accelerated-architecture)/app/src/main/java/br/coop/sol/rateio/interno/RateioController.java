package br.coop.sol.rateio.interno;

import br.coop.sol.rateio.ListaDeRateio;
import br.coop.sol.rateio.ListasDeRateio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.UUID;

@Tag(name = "Rateio")
@RestController
@RequestMapping("/api/usinas/{usinaId}/listas-de-rateio")
class RateioController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ListasDeRateio listas;

    RateioController(ListasDeRateio listas) {
        this.listas = listas;
    }

    record ListaGerada(UUID usinaId, String usina, YearMonth ciclo, int unidades, BigDecimal somaPercentuais) {
    }

    @Operation(summary = "Gera a lista de rateio do próximo ciclo (UC03)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ListaGerada gerar(@PathVariable UUID usinaId) {
        ListaDeRateio lista = listas.gerar(usinaId);
        return new ListaGerada(lista.usinaId(), lista.usina(), lista.ciclo(), lista.cotas().size(),
                lista.somaPercentuais());
    }

    @Operation(summary = "Baixa o arquivo da lista, para o portal da distribuidora")
    @GetMapping(path = "/{ciclo}/arquivo", produces = "text/csv")
    ResponseEntity<String> baixar(@PathVariable UUID usinaId, @PathVariable YearMonth ciclo) {
        String nome = "rateio-" + ciclo + ".csv";
        return ResponseEntity.ok().contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nome).build().toString())
                .body(listas.arquivo(usinaId, ciclo));
    }

    @Operation(summary = "Registra que a lista foi enviada à distribuidora. O ciclo fecha para mudanças (RN04)")
    @PostMapping("/{ciclo}/envio")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void enviar(@PathVariable UUID usinaId, @PathVariable YearMonth ciclo) {
        listas.registrarEnvio(usinaId, ciclo);
    }
}
