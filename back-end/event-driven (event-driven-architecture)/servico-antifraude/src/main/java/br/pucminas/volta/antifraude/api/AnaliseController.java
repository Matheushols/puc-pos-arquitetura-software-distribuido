package br.pucminas.volta.antifraude.api;

import br.pucminas.volta.antifraude.aplicacao.AnalisesManuais;
import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.StatusAnalise;
import br.pucminas.volta.eventos.antifraude.Resultado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** RF05: the fraud panel. */
@RestController
@RequestMapping("/api/v1/fraude/analises")
public class AnaliseController {

    private final AnalisesManuais analises;

    public AnaliseController(AnalisesManuais analises) {
        this.analises = analises;
    }

    public record Decisao(@NotNull Boolean aprovada, @Size(max = 80) String analista) {
    }

    public record Analise(UUID compraId, UUID usuarioId, BigDecimal valor, Instant compradaEm, Resultado resultado,
                          List<String> regrasDisparadas, StatusAnalise status, String analista, Instant decididaEm) {

        static Analise de(Avaliacao avaliacao) {
            return new Analise(avaliacao.compraId(), avaliacao.usuarioId(), avaliacao.valor(), avaliacao.compradaEm(),
                    avaliacao.resultado(), avaliacao.regras(), avaliacao.statusAnalise(), avaliacao.analista(),
                    avaliacao.decididaEm());
        }
    }

    @GetMapping
    public List<Analise> fila(@RequestParam(defaultValue = "PENDENTE") StatusAnalise status) {
        return analises.fila(status).stream().map(Analise::de).toList();
    }

    @PostMapping("/{compraId}")
    public Analise decidir(@PathVariable UUID compraId, @Valid @RequestBody Decisao decisao) {
        return Analise.de(analises.decidir(compraId, decisao.aprovada(), decisao.analista()));
    }
}
