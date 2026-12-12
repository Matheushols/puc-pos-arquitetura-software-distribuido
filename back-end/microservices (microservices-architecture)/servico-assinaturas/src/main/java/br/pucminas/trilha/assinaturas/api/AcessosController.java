package br.pucminas.trilha.assinaturas.api;

import br.pucminas.trilha.assinaturas.aplicacao.Acessos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** contratos/apis/assinaturas-acessos.openapi.yaml. Internal: only the service account reaches it. */
@RestController
@Tag(name = "Interno")
public class AcessosController {

    private final Acessos acessos;

    public AcessosController(Acessos acessos) {
        this.acessos = acessos;
    }

    @GetMapping("/api/v1/acessos")
    @Operation(summary = "Este aluno tem acesso a este curso? (seção 9.5)")
    public Acessos.Acesso consultar(@RequestParam String alunoId, @RequestParam String cursoId) {
        return acessos.consultar(alunoId, cursoId);
    }
}
