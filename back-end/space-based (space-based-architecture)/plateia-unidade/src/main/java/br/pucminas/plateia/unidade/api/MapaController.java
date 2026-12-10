package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.modelo.Bloco;
import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.unidade.erro.Erros;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import br.pucminas.plateia.unidade.grade.Grade;
import com.fasterxml.jackson.annotation.JsonInclude;
import br.pucminas.plateia.unidade.config.ConfiguracaoDocumentacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** RF04: the availability map reads the counters, never the seats; a row reads only its own seats. */
@RestController
@Tag(name = "3. Mapa", description = "RF04")
public class MapaController {

    private final Grade grade;
    private final ServicoFila fila;

    public MapaController(Grade grade, ServicoFila fila) {
        this.grade = grade;
        this.fila = fila;
    }

    public record Disponibilidade(String showId, List<SetorDisponivel> setores) {
    }

    public record SetorDisponivel(String setorId, String nome, String tipo, BigDecimal precoInteira,
                                  BigDecimal precoMeia, int disponiveis, int reservados, int vendidos) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LugaresDaFila(String setorId, String fila, List<LugarVisivel> lugares, List<String> filas) {
    }

    public record LugarVisivel(String lugarId, int numero, EstadoLugar estado) {
    }

    @Operation(summary = "Contadores por setor (exige token admitido)", security = @SecurityRequirement(name = ConfiguracaoDocumentacao.ADMISSAO))
    @GetMapping("/api/v1/shows/{showId}/disponibilidade")
    Disponibilidade disponibilidade(@PathVariable String showId,
                                    @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao,
                                    @RequestHeader(value = Cabecalhos.DISPOSITIVO, required = false) String dispositivo) {
        fila.exigirAdmitido(Cabecalhos.bearer(autorizacao), dispositivo);
        List<Setor> setores = grade.setoresDo(showId);
        Map<String, ContadorSetor> contadores = grade.contadores()
                .getAll(new HashSet<>(setores.stream().map(Setor::setorId).toList()));
        return new Disponibilidade(showId, setores.stream().map(setor -> {
            ContadorSetor contador = contadores.getOrDefault(setor.setorId(), ContadorSetor.inicial(setor.setorId(), 0));
            return new SetorDisponivel(setor.setorId(), setor.nome(), setor.tipo().name(), setor.precoInteira(),
                    setor.precoMeia(), contador.disponiveis(), contador.reservados(), contador.vendidos());
        }).toList());
    }

    /** Without ?fila= it lists the rows of the sector; with it, the seats of that row and their state. */
    @Operation(summary = "Filas de um setor numerado ou os lugares de uma fila", description = "Exemplo: setor CI, fila C-12.")
    @GetMapping("/api/v1/setores/{setorId}/lugares")
    LugaresDaFila lugares(@PathVariable String setorId, @RequestParam(value = "fila", required = false) String nomeFila) {
        Setor setor = grade.setor(setorId)
                .orElseThrow(() -> Erros.naoEncontrado("Setor " + setorId + " não encontrado."));
        if (!setor.numerado()) {
            throw Erros.pedidoInvalido("A pista não tem lugares marcados: veja a disponibilidade do setor.");
        }
        if (nomeFila == null || nomeFila.isBlank()) {
            return new LugaresDaFila(setorId, null, null, filas(setor));
        }
        List<String> ids = setor.lugaresDaFila(nomeFila);
        if (ids.isEmpty()) {
            throw Erros.naoEncontrado("Fila " + nomeFila + " não existe no setor " + setorId + ".");
        }
        List<LugarVisivel> lugares = grade.lugares().getAll(new HashSet<>(ids)).values().stream()
                .sorted(Comparator.comparingInt(Lugar::numero))
                .map(lugar -> new LugarVisivel(lugar.lugarId(), lugar.numero(), lugar.estado()))
                .toList();
        return new LugaresDaFila(setorId, nomeFila, lugares, null);
    }

    private static List<String> filas(Setor setor) {
        List<String> filas = new ArrayList<>();
        for (Bloco bloco : setor.blocos()) {
            for (int fila = 1; fila <= bloco.filas(); fila++) {
                filas.add(Setor.nomeFila(bloco.nome(), fila));
            }
        }
        return filas;
    }
}
