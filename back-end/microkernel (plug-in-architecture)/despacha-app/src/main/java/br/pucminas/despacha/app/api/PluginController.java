package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.api.dto.PluginResponse;
import br.pucminas.despacha.app.api.dto.SaudePluginResponse;
import br.pucminas.despacha.nucleo.plugins.RegistroPlugins;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(Api.V1 + "/plugins")
public class PluginController {

    private final RegistroPlugins registro;

    public PluginController(RegistroPlugins registro) {
        this.registro = registro;
    }

    /** RF02 */
    @GetMapping
    public List<PluginResponse> listar() {
        return registro.instalados().stream().map(Respostas::plugin).toList();
    }

    /** RF10 */
    @GetMapping("/saude")
    public List<SaudePluginResponse> saude() {
        return registro.instalados().stream().map(Respostas::saude).toList();
    }
}
