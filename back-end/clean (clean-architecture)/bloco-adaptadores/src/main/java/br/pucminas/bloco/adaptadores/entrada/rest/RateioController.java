package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.contas.GerarPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.contas.PedidoPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Section 9.1: turns the request into a {@code PedidoFechamento}, calls the use case with a JSON presenter and
 * returns what the presenter built. No rule here.
 */
@RestController
@RequestMapping("/api/v1/condominios/{condominio}/competencias/{competencia}")
public class RateioController {

    private final FecharMesERatear fecharMesERatear;
    private final GerarPrestacaoDeContas gerarPrestacaoDeContas;

    public RateioController(FecharMesERatear fecharMesERatear, GerarPrestacaoDeContas gerarPrestacaoDeContas) {
        this.fecharMesERatear = fecharMesERatear;
        this.gerarPrestacaoDeContas = gerarPrestacaoDeContas;
    }

    @PostMapping("/fechamento")
    public ResponseEntity<?> fechar(Solicitante solicitante, @PathVariable String condominio,
                                    @PathVariable String competencia) {
        var apresentador = new ApresentadorFechamentoJson();
        fecharMesERatear.executar(new PedidoFechamento(solicitante, Entradas.condominio(condominio),
                Entradas.competencia(competencia)), apresentador);
        return apresentador.resposta();
    }

    @GetMapping("/prestacao-de-contas")
    public ResponseEntity<?> prestacaoDeContas(Solicitante solicitante, @PathVariable String condominio,
                                               @PathVariable String competencia) {
        var apresentador = new ApresentadorPrestacaoDeContasJson();
        gerarPrestacaoDeContas.executar(new PedidoPrestacaoDeContas(solicitante, Entradas.condominio(condominio),
                Entradas.competencia(competencia)), apresentador);
        return apresentador.resposta();
    }
}
