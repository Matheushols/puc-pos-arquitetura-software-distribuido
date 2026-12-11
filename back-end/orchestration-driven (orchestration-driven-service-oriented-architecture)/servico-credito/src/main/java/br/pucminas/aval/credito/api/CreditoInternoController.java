package br.pucminas.aval.credito.api;

import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.api.credito.AnaliseAberta;
import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import br.pucminas.aval.credito.aplicacao.Analises;
import br.pucminas.aval.credito.aplicacao.Avaliacoes;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Internal API: only the orchestrator's activities call it (section 14). */
@Hidden
@RestController
@RequestMapping("/interno/v1")
public class CreditoInternoController {

    private final Avaliacoes avaliacoes;
    private final Analises analises;

    public CreditoInternoController(Avaliacoes avaliacoes, Analises analises) {
        this.avaliacoes = avaliacoes;
        this.analises = analises;
    }

    @PostMapping("/biro/consultas")
    public ResultadoBiro consultarBiro(@RequestBody ConsultaBiro consulta) {
        return avaliacoes.consultarBiro(consulta);
    }

    @PostMapping("/fraude/avaliacoes")
    public ResultadoFraude avaliarFraude(@RequestBody AvaliacaoFraude avaliacao) {
        return avaliacoes.avaliarFraude(avaliacao);
    }

    @PostMapping("/politica/avaliacoes")
    public DecisaoPolitica aplicarPolitica(@RequestBody EntradaPolitica entrada) {
        return avaliacoes.aplicarPolitica(entrada);
    }

    @PostMapping("/analises")
    @ResponseStatus(HttpStatus.CREATED)
    public AnaliseAberta abrirAnalise(@RequestBody AberturaAnalise abertura) {
        return new AnaliseAberta(analises.abrir(abertura).id());
    }

    @PostMapping("/analises/{pedidoId}/expiracao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void expirarAnalise(@PathVariable UUID pedidoId) {
        analises.expirar(pedidoId);
    }
}
