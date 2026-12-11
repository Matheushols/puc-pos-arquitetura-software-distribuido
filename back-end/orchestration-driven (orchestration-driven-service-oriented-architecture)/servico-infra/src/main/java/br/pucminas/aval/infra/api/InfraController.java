package br.pucminas.aval.infra.api;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import br.pucminas.aval.infra.persistencia.RepositorioInfra;
import br.pucminas.aval.infra.persistencia.RepositorioInfra.Linha;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** RF11 and RF12. The message goes to the app channel, simulated by the log. */
@RestController
@Tag(name = "Operação e ouvidoria")
public class InfraController {

    private static final Logger LOG = LoggerFactory.getLogger(InfraController.class);
    private static final String CANAL = "APP";

    private final RepositorioInfra repositorio;
    private final Clock relogio;

    public InfraController(RepositorioInfra repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    @Hidden
    @PostMapping("/interno/v1/notificacoes")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void notificar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                          @RequestBody Notificacao notificacao) {
        if (repositorio.registrarNotificacao(notificacao, CANAL, idempotencia, relogio.instant())) {
            // Identifiers only: the message text may carry amounts, never documents or the CPF (section 6.2).
            LOG.info("Notificação {} para o cliente {} do pedido {}", CANAL, notificacao.clienteId(), notificacao.pedidoId());
        }
    }

    @Hidden
    @PostMapping("/interno/v1/auditoria")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void auditar(@RequestHeader(Cabecalhos.IDEMPOTENCIA) String idempotencia,
                        @RequestBody RegistroAuditoria registro) {
        repositorio.registrarAuditoria(registro, idempotencia, relogio.instant());
    }

    @GetMapping("/api/v1/auditoria/{pedidoId}")
    @Operation(summary = "Trilha de auditoria de um pedido (ouvidoria)")
    public List<Linha> auditoria(@PathVariable UUID pedidoId) {
        return repositorio.auditoriaDo(pedidoId);
    }

    @GetMapping("/api/v1/notificacoes/{pedidoId}")
    @Operation(summary = "Notificações enviadas ao cliente sobre um pedido")
    public List<RepositorioInfra.NotificacaoEnviada> notificacoes(@PathVariable UUID pedidoId) {
        return repositorio.notificacoesDo(pedidoId);
    }
}
