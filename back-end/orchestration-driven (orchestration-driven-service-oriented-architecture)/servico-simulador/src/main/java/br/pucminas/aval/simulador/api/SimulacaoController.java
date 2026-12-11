package br.pucminas.aval.simulador.api;

import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Simulacao;
import br.pucminas.aval.simulador.dominio.CalculadoraDeOferta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;

@RestController
@Tag(name = "Simulações")
public class SimulacaoController {

    private final Clock relogio;

    public SimulacaoController(Clock relogio) {
        this.relogio = relogio;
    }

    @PostMapping("/api/v1/simulacoes")
    @Operation(summary = "Simula um empréstimo sem compromisso (RF01)")
    public Simulacao simular(@Valid @RequestBody PedidoSimulacao pedido) {
        LocalDate liberacao = pedido.dataLiberacao() != null ? pedido.dataLiberacao() : LocalDate.now(relogio);
        return CalculadoraDeOferta.calcular(
                new ParametrosOferta(pedido.valor(), pedido.prazoMeses(), pedido.taxaMensal(), liberacao));
    }

    /** Internal: the offer of a request, and later the schedule from the real release day. */
    @PostMapping("/interno/v1/ofertas")
    @Operation(hidden = true)
    public Simulacao ofertar(@RequestBody ParametrosOferta parametros) {
        return CalculadoraDeOferta.calcular(parametros);
    }
}
