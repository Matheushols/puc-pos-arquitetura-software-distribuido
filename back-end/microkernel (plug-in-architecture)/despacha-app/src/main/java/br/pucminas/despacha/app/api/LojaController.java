package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.api.dto.AtivacaoPluginRequest;
import br.pucminas.despacha.app.api.dto.LojaRequest;
import br.pucminas.despacha.app.api.dto.LojaResponse;
import br.pucminas.despacha.app.api.dto.PluginAtivoResponse;
import br.pucminas.despacha.app.api.dto.RegraFreteGratisRequest;
import br.pucminas.despacha.app.api.dto.RegraFreteGratisResponse;
import br.pucminas.despacha.nucleo.dominio.Loja;
import br.pucminas.despacha.nucleo.dominio.PluginAtivo;
import br.pucminas.despacha.nucleo.loja.ServicoLojas;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping(Api.V1 + "/lojas")
public class LojaController {

    private final ServicoLojas lojas;
    private final RegistroPlugins registro;

    public LojaController(ServicoLojas lojas, RegistroPlugins registro) {
        this.lojas = lojas;
        this.registro = registro;
    }

    /** RF01 */
    @PostMapping
    public ResponseEntity<LojaResponse> cadastrar(@Valid @RequestBody LojaRequest request) {
        Loja loja = lojas.cadastrar(request.nome(), request.cnpj(), request.cepOrigem());
        var local = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(loja.id());
        return ResponseEntity.created(local.toUri()).body(Respostas.loja(loja));
    }

    @GetMapping("/{id}")
    public LojaResponse buscar(@PathVariable long id) {
        return Respostas.loja(lojas.buscar(id));
    }

    /** RF03: activates or updates the configuration, validated by the plugin itself. */
    @PutMapping("/{id}/plugins/{pluginId}")
    public PluginAtivoResponse ativarPlugin(@PathVariable long id, @PathVariable String pluginId,
                                            @Valid @RequestBody AtivacaoPluginRequest request) {
        PluginAtivo ativo = lojas.ativarPlugin(id, pluginId, request.configuracao());
        return new PluginAtivoResponse(ativo.pluginId(), registro.exigir(pluginId).nome(), ativo.ativo(),
                ativo.configuracao(), ativo.ativadoEm());
    }

    /** RF04 */
    @DeleteMapping("/{id}/plugins/{pluginId}")
    public ResponseEntity<Void> desativarPlugin(@PathVariable long id, @PathVariable String pluginId) {
        lojas.desativarPlugin(id, pluginId);
        return ResponseEntity.noContent().build();
    }

    /** RF05 */
    @PutMapping("/{id}/regra-frete-gratis")
    public RegraFreteGratisResponse definirRegra(@PathVariable long id, @Valid @RequestBody RegraFreteGratisRequest request) {
        return Respostas.regra(lojas.definirRegraFreteGratis(id, request.valorMinimo(), request.modalidade()));
    }
}
