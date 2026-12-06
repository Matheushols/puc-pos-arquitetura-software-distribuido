package br.pucminas.despacha.app.api;

import br.pucminas.despacha.app.api.dto.EnvioResponse;
import br.pucminas.despacha.nucleo.envio.ServicoEnvio;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(Api.V1 + "/envios")
public class EnvioController {

    private final ServicoEnvio envios;

    public EnvioController(ServicoEnvio envios) {
        this.envios = envios;
    }

    /** RF09 */
    @GetMapping("/{id}")
    public EnvioResponse buscar(@PathVariable long id) {
        return Respostas.envio(envios.buscar(id));
    }

    /** RF09: cancels at the carrier first, then here. */
    @PostMapping("/{id}/cancelar")
    public EnvioResponse cancelar(@PathVariable long id) {
        return Respostas.envio(envios.cancelar(id));
    }
}
