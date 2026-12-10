package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.portaria.ResultadoEntrada;
import br.pucminas.plateia.unidade.portaria.ServicoPortaria;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** RF10: the gate app posts the QR code read at the entrance. */
@RestController
public class PortariaController {

    private final ServicoPortaria portaria;

    public PortariaController(ServicoPortaria portaria) {
        this.portaria = portaria;
    }

    public record PedidoValidacao(String qr) {
    }

    @PostMapping("/api/v1/portaria/validacoes")
    ResultadoEntrada validar(@RequestBody PedidoValidacao pedido) {
        return portaria.validar(pedido.qr());
    }
}
