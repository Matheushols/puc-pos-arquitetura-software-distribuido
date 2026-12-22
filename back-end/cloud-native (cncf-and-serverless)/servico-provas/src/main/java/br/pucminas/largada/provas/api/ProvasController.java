package br.pucminas.largada.provas.api;

import io.swagger.v3.oas.annotations.tags.Tag;
import br.pucminas.largada.plataforma.erros.Problema;
import br.pucminas.largada.plataforma.eventos.EventoNaoPublicadoException;
import br.pucminas.largada.plataforma.eventos.Eventos;
import br.pucminas.largada.plataforma.seguranca.Canal;
import br.pucminas.largada.plataforma.seguranca.ExigeCanal;
import br.pucminas.largada.provas.dados.RepositorioDeProvas;
import br.pucminas.largada.provas.dominio.Categoria;
import br.pucminas.largada.provas.dominio.Lote;
import br.pucminas.largada.provas.dominio.PontoControle;
import br.pucminas.largada.provas.dominio.Prova;
import br.pucminas.largada.provas.dominio.ProvaInvalidaException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Tag(name = "Provas", description = "Cadastro e publicação das provas pelo organizador; consulta pública das provas publicadas.")
@RestController
@RequestMapping("/api/provas")
class ProvasController {

    /** Section 18.2: the 12 replicas of the opening of the Meia Maratona de Curitiba. */
    private static final int REPLICAS_DA_PRE_ESCALA = 12;

    private final RepositorioDeProvas provas;
    private final Eventos eventos;

    ProvasController(RepositorioDeProvas provas, Eventos eventos) {
        this.provas = provas;
        this.eventos = eventos;
    }

    record NovaProva(@NotBlank @Size(max = 120) String nome, @NotNull OffsetDateTime largada,
                     @NotBlank @Size(max = 80) String cidade, @Positive @Max(100_000) int vagas,
                     @NotNull OffsetDateTime aberturaInscricoes, OffsetDateTime cancelamentoAte,
                     @NotEmpty @Size(max = 10) List<@Valid NovoLote> lotes,
                     @NotEmpty @Size(max = 30) List<@Valid NovoPonto> pontos,
                     @NotEmpty @Size(max = 40) List<@Valid NovaCategoria> categorias) {
    }

    record NovoLote(@NotBlank @Size(max = 40) String nome, @NotNull @Positive BigDecimal preco, OffsetDateTime ate,
                    @Positive Integer ateQuantidade) {
    }

    record NovoPonto(@NotBlank @Size(max = 20) String codigo, int ordem, int distanciaM) {
    }

    record NovaCategoria(@NotBlank @Size(max = 40) String nome, int peitoDe, int peitoAte) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ExigeCanal(Canal.ORGANIZADOR)
    Prova criar(@Valid @RequestBody NovaProva nova) {
        Prova prova = Prova.rascunho(nova.nome(), nova.largada().toInstant(), nova.cidade(), nova.vagas(),
                nova.aberturaInscricoes().toInstant(),
                nova.cancelamentoAte() == null ? null : nova.cancelamentoAte().toInstant(),
                nova.lotes().stream().map(l -> new Lote(l.nome(), l.preco(),
                        l.ate() == null ? null : l.ate().toInstant(), l.ateQuantidade())).toList(),
                nova.pontos().stream().map(p -> new PontoControle(p.codigo(), p.ordem(), p.distanciaM())).toList(),
                nova.categorias().stream().map(c -> new Categoria(c.nome(), c.peitoDe(), c.peitoAte())).toList());
        provas.inserir(prova);
        return prova;
    }

    /**
     * The status is saved first and the event published after it. If the event does not reach the stream, the
     * organizer repeats the call, which publishes again with the same id (JetStream drops the duplicate).
     */
    @PostMapping("/{id}/publicacao")
    @ExigeCanal(Canal.ORGANIZADOR)
    Prova publicar(@PathVariable UUID id) {
        Prova prova = buscar(id).publicada();
        provas.marcarPublicada(id);
        try {
            eventos.publicar("eventos.prova.publicada", "prova-publicada-" + id, prova);
        } catch (EventoNaoPublicadoException erro) {
            throw new Problema(HttpStatus.SERVICE_UNAVAILABLE, "evento-pendente",
                    "Prova salva como publicada, mas o aviso aos outros serviços falhou. Repita a publicação.")
                    .com("retryAfter", 5);
        }
        return prova;
    }

    @GetMapping
    List<Prova> publicadas() {
        return provas.publicadas();
    }

    @GetMapping("/{id}")
    Prova uma(@PathVariable UUID id) {
        return buscar(id);
    }

    record PreEscala(String inicio, String fim, int replicas) {
    }

    /** What scripts/agendar-abertura.sh writes into the values of Inscrições in the GitOps repository. */
    @GetMapping("/{id}/pre-escala")
    PreEscala preEscala(@PathVariable UUID id) {
        Prova.PreEscala horario = buscar(id).preEscala();
        return new PreEscala(horario.inicio(), horario.fim(), REPLICAS_DA_PRE_ESCALA);
    }

    private Prova buscar(UUID id) {
        return provas.buscar(id).orElseThrow(() -> Problema.naoEncontrado("Prova não encontrada."));
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> invalida(ProvaInvalidaException erro) {
        return new Problema(HttpStatus.UNPROCESSABLE_ENTITY, "prova-invalida", erro.getMessage()).resposta();
    }
}
