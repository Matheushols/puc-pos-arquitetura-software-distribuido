package br.pucminas.aval.credito.api;

import br.pucminas.aval.credito.aplicacao.Analises;
import br.pucminas.aval.credito.dominio.AnaliseManual;
import br.pucminas.aval.credito.dominio.StatusAnalise;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The analyst's panel. The entry API only lets the panel key through; the analyst is identified by the headers the
 * panel sends (real login is out of scope, section 3.2).
 */
@RestController
@RequestMapping("/api/v1/analises")
@Tag(name = "Análise manual")
public class AnalisesController {

    static final String ANALISTA = "X-Analista";
    static final String CPF_DO_ANALISTA = "X-Analista-Cpf";

    private final Analises analises;

    public AnalisesController(Analises analises) {
        this.analises = analises;
    }

    @GetMapping
    @Operation(summary = "Fila do analista")
    public List<AnaliseResumo> listar(@RequestParam(defaultValue = "PENDENTE") StatusAnalise status) {
        return analises.comStatus(status).stream().map(AnaliseResumo::de).toList();
    }

    @PostMapping("/{pedidoId}/decisao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Decide um pedido em análise manual (RF05): a decisão vai ao processo como sinal")
    public AnaliseResumo decidir(@PathVariable UUID pedidoId, @Valid @RequestBody Decisao decisao,
                                 @RequestHeader(ANALISTA) String analista,
                                 @RequestHeader(CPF_DO_ANALISTA) String cpfDoAnalista) {
        return AnaliseResumo.de(analises.decidir(pedidoId, decisao.aprovada(), decisao.parecer(), analista, cpfDoAnalista));
    }

    public record Decisao(@NotNull Boolean aprovada, @NotBlank @Size(max = 2000) String parecer) {
    }

    /** What the panel shows: no CPF, not even hashed. */
    public record AnaliseResumo(UUID pedidoId, BigDecimal valor, BigDecimal renda, String motivo, StatusAnalise status,
                                String analista, String parecer, Instant abertaEm, Instant decididaEm) {

        static AnaliseResumo de(AnaliseManual a) {
            return new AnaliseResumo(a.pedidoId(), a.valor(), a.renda(), a.motivo(), a.status(), a.analista(),
                    a.parecer(), a.abertaEm(), a.decididaEm());
        }
    }
}
