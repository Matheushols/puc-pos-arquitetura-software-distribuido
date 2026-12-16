package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.ConsultarCobrancasDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.EmitirCobrancas;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoCobrancasDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoInadimplencia;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** RF04 and RF06, and the charges of one unit. */
@RestController
public class CobrancaController {

    private final EmitirCobrancas emitirCobrancas;
    private final ConsultarCobrancasDaUnidade consultarCobrancasDaUnidade;
    private final ConsultarInadimplencia consultarInadimplencia;

    public CobrancaController(EmitirCobrancas emitirCobrancas,
                              ConsultarCobrancasDaUnidade consultarCobrancasDaUnidade,
                              ConsultarInadimplencia consultarInadimplencia) {
        this.emitirCobrancas = emitirCobrancas;
        this.consultarCobrancasDaUnidade = consultarCobrancasDaUnidade;
        this.consultarInadimplencia = consultarInadimplencia;
    }

    @PostMapping("/api/v1/condominios/{condominio}/competencias/{competencia}/cobrancas")
    public ResponseEntity<?> emitir(Solicitante solicitante, @PathVariable String condominio,
                                    @PathVariable String competencia) {
        var apresentador = new ApresentadorEmissaoJson();
        emitirCobrancas.executar(new PedidoEmissao(solicitante, Entradas.condominio(condominio),
                Entradas.competencia(competencia)), apresentador);
        return apresentador.resposta();
    }

    @GetMapping("/api/v1/unidades/{unidade}/cobrancas")
    public ResponseEntity<?> daUnidade(Solicitante solicitante, @PathVariable String unidade) {
        var apresentador = new ApresentadorCobrancasDaUnidadeJson();
        consultarCobrancasDaUnidade.executar(new PedidoCobrancasDaUnidade(solicitante, Entradas.unidade(unidade)),
                apresentador);
        return apresentador.resposta();
    }

    @GetMapping("/api/v1/condominios/{condominio}/inadimplentes")
    public ResponseEntity<?> inadimplentes(Solicitante solicitante, @PathVariable String condominio) {
        var apresentador = new ApresentadorInadimplenciaJson();
        consultarInadimplencia.executar(new PedidoInadimplencia(solicitante, Entradas.condominio(condominio)),
                apresentador);
        return apresentador.resposta();
    }
}
