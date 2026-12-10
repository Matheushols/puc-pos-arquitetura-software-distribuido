package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.unidade.config.PropriedadesUnidade;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import br.pucminas.plateia.unidade.grade.Grade;
import br.pucminas.plateia.unidade.show.PedidoShow;
import br.pucminas.plateia.unidade.show.ServicoShow;
import jakarta.validation.Valid;
import br.pucminas.plateia.unidade.config.ConfiguracaoDocumentacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** RF01, for the producer, plus the public page of the show and the live admission pace (RN02). */
@RestController
@Tag(name = "1. Shows", description = "RF01, para a produtora")
public class ShowController {

    private final ServicoShow shows;
    private final ServicoFila fila;
    private final Grade grade;
    private final PropriedadesUnidade propriedades;

    public ShowController(ServicoShow shows, ServicoFila fila, Grade grade, PropriedadesUnidade propriedades) {
        this.shows = shows;
        this.fila = fila;
        this.grade = grade;
        this.propriedades = propriedades;
    }

    public record VisaoShow(String id, String nome, String local, Instant abertura, Instant inicio, int lotacao,
                            int cotaMeia, BigDecimal taxaConveniencia, List<VisaoSetor> setores) {
    }

    public record VisaoSetor(String id, String nome, String tipo, BigDecimal precoInteira, BigDecimal precoMeia,
                             int capacidade) {
    }

    public record PedidoRitmo(int porMinuto) {
    }

    @Operation(summary = "Cadastra show, setores, lugares e preços", security = @SecurityRequirement(name = ConfiguracaoDocumentacao.PRODUTORA))
    @PostMapping("/api/v1/shows")
    @ResponseStatus(HttpStatus.CREATED)
    VisaoShow cadastrar(@Parameter(hidden = true) @RequestHeader(value = Cabecalhos.CHAVE_PRODUTORA, required = false) String chave,
                        @Valid @RequestBody PedidoShow pedido) {
        Cabecalhos.exigirProdutora(chave, propriedades.chaveProdutora());
        return visao(shows.cadastrar(pedido));
    }

    @Operation(summary = "Show, setores e preços")
    @GetMapping("/api/v1/shows/{id}")
    VisaoShow detalhar(@PathVariable String id) {
        return visao(grade.show(id).orElseThrow(() -> Erros.naoEncontrado("Show " + id + " não encontrado.")));
    }

    @Operation(summary = "Muda o ritmo de admissão ao vivo (RN02)", security = @SecurityRequirement(name = ConfiguracaoDocumentacao.PRODUTORA))
    @PutMapping("/api/v1/shows/{id}/ritmo-admissao")
    Map<String, Integer> definirRitmo(@Parameter(hidden = true) @RequestHeader(value = Cabecalhos.CHAVE_PRODUTORA, required = false) String chave,
                                      @PathVariable String id, @RequestBody PedidoRitmo pedido) {
        Cabecalhos.exigirProdutora(chave, propriedades.chaveProdutora());
        fila.definirRitmo(pedido.porMinuto());
        return Map.of("porMinuto", fila.ritmoPorMinuto(id));
    }

    private VisaoShow visao(Show show) {
        List<VisaoSetor> setores = grade.setoresDo(show.showId()).stream().map(ShowController::visao).toList();
        return new VisaoShow(show.showId(), show.nome(), show.local(), show.abertura(), show.inicio(),
                show.lotacao(), show.cotaMeia(), show.taxaConveniencia(), setores);
    }

    private static VisaoSetor visao(Setor setor) {
        return new VisaoSetor(setor.setorId(), setor.nome(), setor.tipo().name(), setor.precoInteira(),
                setor.precoMeia(), setor.capacidade());
    }
}
