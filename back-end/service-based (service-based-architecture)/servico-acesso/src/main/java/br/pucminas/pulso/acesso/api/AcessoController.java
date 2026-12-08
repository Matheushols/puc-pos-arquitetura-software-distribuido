package br.pucminas.pulso.acesso.api;

import br.pucminas.pulso.acesso.api.dto.CatracaRequest;
import br.pucminas.pulso.acesso.api.dto.CatracaResponse;
import br.pucminas.pulso.acesso.api.dto.ListaLocalResponse;
import br.pucminas.pulso.acesso.api.dto.PassagemOfflineRequest;
import br.pucminas.pulso.acesso.api.dto.VerificacaoRequest;
import br.pucminas.pulso.acesso.api.dto.VerificacaoResponse;
import br.pucminas.pulso.acesso.negocio.PassagemOffline;
import br.pucminas.pulso.acesso.negocio.ServicoAcesso;
import br.pucminas.pulso.acesso.negocio.ServicoCatracas;
import br.pucminas.pulso.acesso.negocio.ServicoListaLocal;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * RF10 and RF11. The entry API validates the turnstile's key and tells which turnstile it belongs to
 * in X-Pulso-Catraca; this service is only reachable through it or from the internal network.
 */
@RestController
@RequestMapping("/api/v1/acesso")
public class AcessoController {

    static final String CATRACA_DA_CHAVE = "X-Pulso-Catraca";
    private static final int MAXIMO_POR_LOTE = 5000;

    private final ServicoAcesso acesso;
    private final ServicoListaLocal listaLocal;
    private final ServicoCatracas catracas;

    public AcessoController(ServicoAcesso acesso, ServicoListaLocal listaLocal, ServicoCatracas catracas) {
        this.acesso = acesso;
        this.listaLocal = listaLocal;
        this.catracas = catracas;
    }

    /** 200 even when the answer is no: the question was answered (section 14.3). */
    @PostMapping("/verificacoes")
    VerificacaoResponse verificar(@Valid @RequestBody VerificacaoRequest pedido,
                                  @Parameter(hidden = true) @RequestHeader(name = CATRACA_DA_CHAVE, required = false) String catracaDaChave) {
        return VerificacaoResponse.de(acesso.verificar(pedido.carteirinha(), pedido.catraca(), catracaDaChave));
    }

    @GetMapping("/catracas/{identificador}/lista-local")
    ListaLocalResponse listaLocal(@PathVariable String identificador,
                                  @Parameter(hidden = true) @RequestHeader(name = CATRACA_DA_CHAVE, required = false) String catracaDaChave) {
        return ListaLocalResponse.de(listaLocal.gerar(identificador, catracaDaChave));
    }

    @PostMapping("/catracas/{identificador}/passagens-offline")
    ResponseEntity<Map<String, Integer>> passagensOffline(
            @PathVariable String identificador,
            @Parameter(hidden = true) @RequestHeader(name = CATRACA_DA_CHAVE, required = false) String catracaDaChave,
            @RequestBody @Size(max = MAXIMO_POR_LOTE) List<@Valid PassagemOfflineRequest> passagens) {
        int novas = listaLocal.receberOffline(identificador, catracaDaChave, passagens.stream()
                .map(p -> new PassagemOffline(p.carteirinha(), p.ocorridaEm(), p.liberada(), p.motivo()))
                .toList());
        return ResponseEntity.accepted().body(Map.of("recebidas", passagens.size(), "novas", novas));
    }

    @PostMapping("/catracas")
    ResponseEntity<CatracaResponse> cadastrarCatraca(@Valid @RequestBody CatracaRequest pedido) {
        CatracaResponse catraca = CatracaResponse.de(catracas.cadastrar(pedido.unidadeId(), pedido.identificador()));
        return ResponseEntity.created(URI.create("/api/v1/acesso/catracas/" + catraca.identificador())).body(catraca);
    }

    @GetMapping("/catracas")
    List<CatracaResponse> listarCatracas() {
        return catracas.listar().stream().map(CatracaResponse::de).toList();
    }
}
