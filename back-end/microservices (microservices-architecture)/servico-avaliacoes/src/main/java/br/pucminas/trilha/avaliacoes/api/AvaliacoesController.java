package br.pucminas.trilha.avaliacoes.api;

import br.pucminas.trilha.avaliacoes.aplicacao.Avaliacoes;
import br.pucminas.trilha.avaliacoes.dominio.Avaliacao;
import br.pucminas.trilha.avaliacoes.dominio.NotaDoCurso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Avaliações")
public class AvaliacoesController {

    private final Avaliacoes avaliacoes;

    public AvaliacoesController(Avaliacoes avaliacoes) {
        this.avaliacoes = avaliacoes;
    }

    @PutMapping("/api/v1/cursos/{cursoId}/avaliacao")
    @Operation(summary = "Avalia o curso, ou edita a avaliação que já fez (RN13)")
    public AvaliacaoResposta avaliar(@AuthenticationPrincipal Jwt token, @PathVariable String cursoId,
                                     @Valid @RequestBody PedidoDeAvaliacao pedido) {
        return AvaliacaoResposta.de(avaliacoes.avaliar(token.getSubject(), cursoId, pedido.nota(), pedido.comentario()));
    }

    @GetMapping("/api/v1/avaliacoes/cursos/{cursoId}")
    @Operation(summary = "Nota do curso (ou \"novo\") e as avaliações mais recentes")
    public AvaliacoesDoCurso doCurso(@PathVariable String cursoId) {
        NotaDoCurso nota = avaliacoes.nota(cursoId);
        return new AvaliacoesDoCurso(cursoId, nota.nota(), nota.totalAvaliacoes(), nota.novo(),
                avaliacoes.recentes(cursoId).stream().map(AvaliacaoResposta::de).toList());
    }

    @PostMapping("/api/v1/avaliacoes/{id}/ocultacao")
    @Operation(summary = "Oculta o comentário de uma avaliação (moderação, admin)")
    public AvaliacaoResposta ocultar(@PathVariable UUID id) {
        return AvaliacaoResposta.de(avaliacoes.ocultar(id));
    }

    public record PedidoDeAvaliacao(@NotNull @Min(1) @Max(5) Integer nota,
                                    @Size(max = Avaliacao.TAMANHO_DO_COMENTARIO) String comentario) {
    }

    /** No student id: a public page does not tell who wrote what. */
    public record AvaliacaoResposta(UUID id, int nota, String comentario, Instant atualizadaEm) {
        static AvaliacaoResposta de(Avaliacao a) {
            return new AvaliacaoResposta(a.id(), a.nota(), a.comentarioVisivel(), a.atualizadaEm());
        }
    }

    public record AvaliacoesDoCurso(String cursoId, BigDecimal nota, int totalAvaliacoes, boolean novo,
                                    List<AvaliacaoResposta> recentes) {
    }
}
