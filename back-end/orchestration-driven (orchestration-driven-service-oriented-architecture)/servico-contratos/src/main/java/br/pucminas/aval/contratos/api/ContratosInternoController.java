package br.pucminas.aval.contratos.api;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.ContratoGerado;
import br.pucminas.aval.api.contratos.EnvelopeEnviado;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.contratos.aplicacao.Contratos;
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

@Hidden
@RestController
@RequestMapping("/interno/v1/contratos")
public class ContratosInternoController {

    private final Contratos contratos;

    public ContratosInternoController(Contratos contratos) {
        this.contratos = contratos;
    }

    @PostMapping
    public ContratoGerado gerar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                @RequestBody NovoContrato novo) {
        return new ContratoGerado(contratos.gerar(novo).id());
    }

    @PostMapping("/{pedidoId}/envelope")
    public EnvelopeEnviado enviar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                  @PathVariable UUID pedidoId) {
        return new EnvelopeEnviado(contratos.enviarParaAssinatura(pedidoId));
    }

    @PostMapping("/{pedidoId}/envelope/cancelamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelarEnvelope(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                 @PathVariable UUID pedidoId) {
        contratos.cancelarEnvelope(pedidoId);
    }

    @PostMapping("/{pedidoId}/cancelamento")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia, @PathVariable UUID pedidoId) {
        contratos.cancelar(pedidoId);
    }

    @PostMapping("/{pedidoId}/ativacao")
    public ContratoGerado ativar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                                 @PathVariable UUID pedidoId, @RequestBody Ativacao ativacao) {
        return new ContratoGerado(contratos.ativar(pedidoId, ativacao).id());
    }
}
