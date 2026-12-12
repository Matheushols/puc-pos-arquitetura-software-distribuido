package br.pucminas.trilha.aprendizado.api;

import br.pucminas.trilha.aprendizado.aplicacao.Inscricoes;
import br.pucminas.trilha.aprendizado.aplicacao.Progresso;
import br.pucminas.trilha.aprendizado.dominio.Matricula;
import br.pucminas.trilha.plataforma.seguranca.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Aprendizado")
public class AprendizadoController {

    private final Inscricoes inscricoes;
    private final Progresso progresso;

    public AprendizadoController(Inscricoes inscricoes, Progresso progresso) {
        this.inscricoes = inscricoes;
        this.progresso = progresso;
    }

    @PostMapping("/api/v1/matriculas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Matricula o aluno num curso (assinante ou comprador)")
    public MatriculaResposta matricular(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PedidoDeMatricula pedido) {
        return MatriculaResposta.de(inscricoes.matricular(token.getSubject(), pedido.cursoId()));
    }

    @GetMapping("/api/v1/matriculas")
    @Operation(summary = "Matrículas do aluno")
    public List<MatriculaResposta> minhas(@AuthenticationPrincipal Jwt token) {
        return inscricoes.doAluno(token.getSubject()).stream().map(MatriculaResposta::de).toList();
    }

    @GetMapping("/api/v1/matriculas/{id}/continuar")
    @Operation(summary = "Continuar de onde parei: próxima aula e posição")
    public Progresso.Continuar continuar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return progresso.continuar(token.getSubject(), id);
    }

    @PutMapping("/api/v1/progresso")
    @Operation(summary = "Posição do player, enviada a cada 15 segundos")
    public Progresso.Situacao registrar(@AuthenticationPrincipal Jwt token, @Valid @RequestBody PedidoDeProgresso pedido) {
        return progresso.registrar(Usuario.de(token), pedido.matriculaId(), pedido.aulaId(), pedido.posicaoSegundos());
    }

    public record PedidoDeMatricula(@NotBlank String cursoId) {
    }

    public record PedidoDeProgresso(@NotNull UUID matriculaId, @NotBlank String aulaId,
                                    @NotNull @Min(0) @Max(86_400) Integer posicaoSegundos) {
    }

    public record MatriculaResposta(UUID id, String cursoId, String origem, String status, double percentual) {
        static MatriculaResposta de(Matricula m) {
            return new MatriculaResposta(m.id(), m.cursoId(), m.origem(), m.status().name(), m.percentual());
        }
    }
}
