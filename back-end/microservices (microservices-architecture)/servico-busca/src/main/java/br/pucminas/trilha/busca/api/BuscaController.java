package br.pucminas.trilha.busca.api;

import br.pucminas.trilha.busca.dominio.Consulta;
import br.pucminas.trilha.busca.indice.Busca;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Busca")
public class BuscaController {

    private final Busca busca;

    public BuscaController(Busca busca) {
        this.busca = busca;
    }

    @GetMapping("/api/v1/busca")
    @Operation(summary = "Busca cursos por texto, categoria e nível; ordem: relevancia, nota, preco ou recentes")
    public Busca.Resultado buscar(@RequestParam(required = false) String q,
                                  @RequestParam(required = false) String categoria,
                                  @RequestParam(required = false) String nivel,
                                  @RequestParam(required = false) String ordem,
                                  @RequestParam(required = false) Integer tamanho) {
        return busca.buscar(Consulta.de(q, categoria, nivel, ordem, tamanho));
    }
}
