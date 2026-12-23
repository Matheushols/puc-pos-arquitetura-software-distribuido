package br.coop.sol.assistente.api;

import br.coop.sol.assistente.avaliacao.Avaliacao;
import br.coop.sol.assistente.indexacao.Indexacao;
import br.coop.sol.assistente.perguntas.Impacto;
import br.coop.sol.assistente.perguntas.Perguntas;
import br.coop.sol.assistente.revisao.RevisaoDeAdr;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.info.Info;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@OpenAPIDefinition(info = @Info(title = "Assistente de arquitetura do Sol", version = "v1",
        description = "Responde com fonte e revisa ADRs usando só a pasta docs/ e modelos locais. Não decide nada."))
@RestController
class AssistenteController {

    private final Indexacao indexacao;
    private final Perguntas perguntas;
    private final Impacto impacto;
    private final RevisaoDeAdr revisao;
    private final Avaliacao avaliacao;

    AssistenteController(Indexacao indexacao, Perguntas perguntas, Impacto impacto, RevisaoDeAdr revisao,
                         Avaliacao avaliacao) {
        this.indexacao = indexacao;
        this.perguntas = perguntas;
        this.impacto = impacto;
        this.revisao = revisao;
        this.avaliacao = avaliacao;
    }

    record Pergunta(@NotBlank @Size(max = 500) String pergunta) {
    }

    @Operation(summary = "Atualiza o índice com os documentos que mudaram")
    @PostMapping("/indexar")
    Indexacao.Resultado indexar() {
        return indexacao.indexar();
    }

    @Operation(summary = "Responde com base nos documentos, citando a fonte")
    @PostMapping("/perguntar")
    Perguntas.Resposta perguntar(@Valid @RequestBody Pergunta pergunta) {
        return perguntas.responder(pergunta.pergunta());
    }

    @Operation(summary = "Lista quem cita uma regra, um requisito, um caso de uso ou uma ADR. Sem IA")
    @GetMapping("/impacto/{codigo}")
    Impacto.Resultado impacto(@PathVariable String codigo) {
        return impacto.de(codigo);
    }

    @Operation(summary = "Revisa uma ADR: estrutura, licenças e conflito com as aceitas")
    @PostMapping(path = "/revisar-adr", consumes = {"text/markdown", "text/plain"})
    RevisaoDeAdr.Resultado revisar(@RequestBody String markdown) {
        return revisao.revisar(markdown);
    }

    @Operation(summary = "Roda o conjunto de avaliação, inteiro ou só os ids informados")
    @PostMapping("/avaliar")
    Avaliacao.Resultado avaliar(@RequestParam(defaultValue = "") Set<String> ids) {
        return avaliacao.avaliar(ids);
    }

    @ExceptionHandler
    ProblemDetail documentoInvalido(IllegalArgumentException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, erro.getMessage());
    }
}
