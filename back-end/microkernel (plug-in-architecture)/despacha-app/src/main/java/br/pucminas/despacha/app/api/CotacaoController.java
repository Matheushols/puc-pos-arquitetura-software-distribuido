package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.api.dto.CotacaoRequest;
import br.pucminas.despacha.app.api.dto.CotacaoResponse;
import br.pucminas.despacha.app.api.dto.EnvioRequest;
import br.pucminas.despacha.app.api.dto.EnvioResponse;
import br.pucminas.despacha.nucleo.cotacao.ServicoCotacao;
import br.pucminas.despacha.nucleo.cotacao.SolicitacaoCotacao;
import br.pucminas.despacha.nucleo.dominio.Cotacao;
import br.pucminas.despacha.nucleo.dominio.Envio;
import br.pucminas.despacha.nucleo.envio.ServicoEnvio;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping(Api.V1)
public class CotacaoController {

    private final ServicoCotacao cotacoes;
    private final ServicoEnvio envios;

    public CotacaoController(ServicoCotacao cotacoes, ServicoEnvio envios) {
        this.cotacoes = cotacoes;
        this.envios = envios;
    }

    /** RF06 */
    @PostMapping("/lojas/{id}/cotacoes")
    public ResponseEntity<CotacaoResponse> cotar(@PathVariable long id, @Valid @RequestBody CotacaoRequest request) {
        var pacote = request.pacote();
        Cotacao cotacao = cotacoes.cotar(id, new SolicitacaoCotacao(request.cepDestino(), request.valorPedido(),
                pacote.comprimentoCm(), pacote.larguraCm(), pacote.alturaCm(), pacote.pesoRealKg()));
        return ResponseEntity.created(local("/cotacoes/{id}", cotacao.id())).body(Respostas.cotacao(cotacao));
    }

    /** RF07 */
    @GetMapping("/cotacoes/{id}")
    public CotacaoResponse buscar(@PathVariable long id) {
        return Respostas.cotacao(cotacoes.buscar(id));
    }

    /** RF08 */
    @PostMapping("/cotacoes/{id}/envio")
    public ResponseEntity<EnvioResponse> criarEnvio(@PathVariable long id, @Valid @RequestBody EnvioRequest request) {
        Envio envio = envios.criar(id, request.opcaoId(), request.numeroPedidoLoja().strip());
        return ResponseEntity.created(local("/envios/{id}", envio.id())).body(Respostas.envio(envio));
    }

    private static URI local(String caminho, long id) {
        return ServletUriComponentsBuilder.fromCurrentContextPath().path(Api.V1 + caminho).buildAndExpand(id).toUri();
    }
}
