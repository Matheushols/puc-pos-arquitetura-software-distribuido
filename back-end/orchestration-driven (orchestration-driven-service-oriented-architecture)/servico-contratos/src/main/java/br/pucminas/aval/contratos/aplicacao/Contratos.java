package br.pucminas.aval.contratos.aplicacao;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.comum.erros.ConflitoException;
import br.pucminas.aval.comum.erros.NaoEncontradoException;
import br.pucminas.aval.contratos.assinatura.ProvedorAssinatura;
import br.pucminas.aval.contratos.aviso.Avisador;
import br.pucminas.aval.contratos.dominio.Contrato;
import br.pucminas.aval.contratos.dominio.StatusContrato;
import br.pucminas.aval.contratos.persistencia.RepositorioContratos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Every operation is keyed by the request, idempotent, and commutes with its compensation (section 10.4). A contract
 * is never deleted: compensating means a new status, kept for the audit.
 */
@Service
public class Contratos {

    private static final Logger LOG = LoggerFactory.getLogger(Contratos.class);

    private final RepositorioContratos repositorio;
    private final ProvedorAssinatura provedor;
    private final Avisador avisador;
    private final Clock relogio;

    public Contratos(RepositorioContratos repositorio, ProvedorAssinatura provedor, Avisador avisador, Clock relogio) {
        this.repositorio = repositorio;
        this.provedor = provedor;
        this.avisador = avisador;
        this.relogio = relogio;
    }

    @Transactional
    public Contrato gerar(NovoContrato novo) {
        return repositorio.doPedidoParaAlterar(novo.pedidoId())
                .orElseGet(() -> repositorio.inserir(novo.pedidoId(), novo.clienteId(), novo.oferta(), relogio.instant()));
    }

    @Transactional
    public String enviarParaAssinatura(UUID pedidoId) {
        Contrato contrato = existente(pedidoId);
        if (contrato.envelopeId() != null) {
            return contrato.envelopeId();
        }
        if (contrato.status() != StatusContrato.GERADO) {
            throw new ConflitoException("O contrato está " + contrato.status() + ": não vai para assinatura.");
        }
        String envelope = provedor.criarEnvelope(pedidoId, contrato.id());
        repositorio.registrarEnvelope(contrato.id(), envelope, relogio.instant());
        return envelope;
    }

    /** Compensation 3. A signed envelope is only archived: the provider is not asked to cancel it. */
    @Transactional
    public void cancelarEnvelope(UUID pedidoId) {
        Optional<Contrato> existente = repositorio.doPedidoParaAlterar(pedidoId);
        if (existente.isEmpty() || existente.get().envelopeId() == null || existente.get().envelopeCancelado()) {
            return;
        }
        Contrato contrato = existente.get();
        if (contrato.status() == StatusContrato.ATIVO) {
            LOG.warn("Cancelamento do envelope ignorado: o contrato do pedido {} já está ativo", pedidoId);
            return;
        }
        if (contrato.status() == StatusContrato.AGUARDANDO_ASSINATURA) {
            provedor.cancelar(contrato.envelopeId());
        } else {
            LOG.info("Envelope do pedido {} já assinado: arquivado, sem cancelar no provedor", pedidoId);
        }
        repositorio.registrarEnvelopeCancelado(contrato.id(), relogio.instant());
    }

    /** Compensation 2. */
    @Transactional
    public void cancelar(UUID pedidoId) {
        Optional<Contrato> existente = repositorio.doPedidoParaAlterar(pedidoId);
        if (existente.isEmpty()) {
            repositorio.inserirCancelado(pedidoId, relogio.instant());
            return;
        }
        Contrato contrato = existente.get();
        switch (contrato.status()) {
            case CANCELADO -> LOG.debug("Contrato do pedido {} já cancelado", pedidoId);
            // After the PIX there is no way back (section 10.3).
            case ATIVO -> LOG.warn("Cancelamento ignorado: o contrato do pedido {} já está ativo", pedidoId);
            default -> repositorio.mudarStatus(contrato.id(), StatusContrato.CANCELADO, relogio.instant());
        }
    }

    /** RN17: only after the PIX. Repeating it keeps the schedule already written. */
    @Transactional
    public Contrato ativar(UUID pedidoId, Ativacao ativacao) {
        Contrato contrato = existente(pedidoId);
        if (contrato.status() == StatusContrato.ATIVO) {
            return contrato;
        }
        if (contrato.status() != StatusContrato.ASSINADO) {
            throw new ConflitoException("O contrato está " + contrato.status() + ": só um contrato assinado é ativado.");
        }
        repositorio.ativar(contrato.id(), ativacao.liberadoEm(), ativacao.parcelas(), relogio.instant());
        return repositorio.doPedido(pedidoId);
    }

    /**
     * The provider's callback, already authenticated. The status is confirmed with the provider before anything changes,
     * and the notice goes again on a repeated callback, so a lost notice is recovered by the provider's own retry.
     */
    @Transactional
    public void assinaturaConcluida(String envelopeId) {
        Contrato contrato = repositorio.doEnvelopeParaAlterar(envelopeId)
                .orElseThrow(() -> new NaoEncontradoException("Envelope desconhecido."));
        if (contrato.status() == StatusContrato.CANCELADO || contrato.envelopeCancelado()) {
            LOG.info("Assinatura do envelope {} chegou depois do cancelamento: ignorada", envelopeId);
            return;
        }
        if (!provedor.assinado(envelopeId)) {
            throw new ConflitoException("O provedor não confirma a assinatura deste envelope.");
        }
        if (contrato.status() == StatusContrato.AGUARDANDO_ASSINATURA) {
            repositorio.mudarStatus(contrato.id(), StatusContrato.ASSINADO, relogio.instant());
        }
        avisador.avisar(Aviso.assinaturaConcluida(contrato.pedidoId(), envelopeId));
    }

    private Contrato existente(UUID pedidoId) {
        return repositorio.doPedidoParaAlterar(pedidoId)
                .orElseThrow(() -> new NaoEncontradoException("O pedido " + pedidoId + " não tem contrato."));
    }
}
