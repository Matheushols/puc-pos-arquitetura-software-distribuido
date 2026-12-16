package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.despesas.LancarDespesa;
import br.pucminas.bloco.casosdeuso.despesas.PedidoDespesa;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/** RF02. */
@RestController
public class DespesaController {

    record DespesaInformada(String categoria, String descricao, BigDecimal valor) {
    }

    private final LancarDespesa lancarDespesa;

    public DespesaController(LancarDespesa lancarDespesa) {
        this.lancarDespesa = lancarDespesa;
    }

    @PostMapping("/api/v1/condominios/{condominio}/competencias/{competencia}/despesas")
    public ResponseEntity<?> lancar(Solicitante solicitante, @PathVariable String condominio,
                                    @PathVariable String competencia, @RequestBody DespesaInformada corpo) {
        var apresentador = new ApresentadorDespesaJson();
        lancarDespesa.executar(new PedidoDespesa(solicitante, Entradas.condominio(condominio),
                Entradas.competencia(competencia), Entradas.categoria(corpo.categoria()), corpo.descricao(),
                Entradas.dinheiro(corpo.valor())), apresentador);
        return apresentador.resposta();
    }
}
