package br.pucminas.aval.pagamentos.api;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.NovaReserva;
import br.pucminas.aval.api.pagamentos.ReservaCriada;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.pagamentos.aplicacao.Caixa;
import br.pucminas.aval.pagamentos.aplicacao.Depositos;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Pagamentos has no public route: only the orchestrator moves money. */
@Hidden
@RestController
@RequestMapping("/interno/v1")
public class PagamentosInternoController {

    private final Caixa caixa;
    private final Depositos depositos;

    public PagamentosInternoController(Caixa caixa, Depositos depositos) {
        this.caixa = caixa;
        this.depositos = depositos;
    }

    @PostMapping("/caixa/reservas")
    public ReservaCriada reservar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                  @RequestBody NovaReserva reserva) {
        return new ReservaCriada(caixa.reservar(reserva.pedidoId(), reserva.valor()).id());
    }

    @PostMapping("/caixa/reservas/{pedidoId}/liberacao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void liberar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia, @PathVariable UUID pedidoId) {
        caixa.liberar(pedidoId);
    }

    @PostMapping("/pix")
    public ResultadoPix depositar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                  @RequestBody Deposito deposito) {
        return depositos.depositar(deposito, idempotencia);
    }
}
