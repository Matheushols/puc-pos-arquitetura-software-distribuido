package br.pucminas.aval.solicitacoes.aplicacao;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.comum.erros.AcessoNegadoException;
import br.pucminas.aval.comum.erros.ConflitoException;
import br.pucminas.aval.comum.erros.NaoEncontradoException;
import br.pucminas.aval.comum.erros.RegraVioladaException;
import br.pucminas.aval.comum.seguranca.Cpf;
import br.pucminas.aval.comum.seguranca.HashDeCpf;
import br.pucminas.aval.fluxo.DecisaoAnalista;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import br.pucminas.aval.solicitacoes.dominio.Limites;
import br.pucminas.aval.solicitacoes.dominio.OfertaExpiradaException;
import br.pucminas.aval.solicitacoes.dominio.Pedido;
import br.pucminas.aval.solicitacoes.persistencia.RepositorioPedidos;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * The business service (section 7.1): entry points for business actions with no logic of their own. It starts the
 * process and hands the customer's actions to it as signals; what happens next is the orchestrator's decision.
 */
@Service
public class Solicitacoes {

    static final String OFERTA_EXPIRADA = "Oferta expirada";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final RepositorioPedidos pedidos;
    private final Processos processos;
    private final HashDeCpf hashDeCpf;
    private final Clock relogio;

    public Solicitacoes(RepositorioPedidos pedidos, Processos processos, HashDeCpf hashDeCpf, Clock relogio) {
        this.pedidos = pedidos;
        this.processos = processos;
        this.hashDeCpf = hashDeCpf;
        this.relogio = relogio;
    }

    /**
     * RF02. The insert and the start share the transaction: if the engine refuses (same CPF running, or down), the row
     * is not kept; if the partial unique index refuses, nothing starts.
     */
    @Transactional
    public Pedido solicitar(NovoPedido novo, String cpfDoChamador) {
        validar(novo, cpfDoChamador);
        String cpf = Cpf.normalizar(novo.cpf());
        String cpfHash = hashDeCpf.de(cpf);
        encerrarPedidoAnteriorSeTerminou(cpfHash);

        String workflowId = Processos.idDoFluxo(cpfHash);
        Pedido pedido = new Pedido(UUID.randomUUID(), cpfHash, novo.valor(), novo.prazoMeses(), workflowId, null,
                Situacao.EM_ANALISE, false, relogio.instant());
        try {
            pedidos.inserir(pedido);
        } catch (DuplicateKeyException e) {
            throw new ConflitoException("Já existe um pedido em andamento para este CPF.");
        }
        String runId = processos.iniciar(workflowId, new PedidoConcessao(pedido.id(),
                new DadosCliente(cpf, novo.nome(), novo.nascimento(), novo.email(), novo.telefone()),
                novo.valor(), novo.prazoMeses(), novo.renda(), novo.chavePix()));
        pedidos.registrarExecucao(pedido.id(), runId);
        return pedido;
    }

    /** RF03: asks the process; the stored summary is only a fallback while the engine cannot answer. */
    public SituacaoConcessao situacao(UUID pedidoId, String cpfDoChamador) {
        Pedido pedido = doCliente(pedidoId, cpfDoChamador);
        return processos.consultarSePossivel(pedido.workflowId(), pedido.runId())
                .map(atual -> {
                    pedidos.atualizarSituacao(pedidoId, atual.situacao(), relogio.instant());
                    return atual;
                })
                .orElseGet(() -> new SituacaoConcessao(pedido.situacaoResumo(),
                        "Situação registrada; o motor não respondeu agora", null, null, null, java.util.List.of()));
    }

    /** RF06. 410 once the 72 hours are over, even if the timer of the process has not fired yet. */
    public void responderOferta(UUID pedidoId, boolean aceita, String cpfDoChamador) {
        Pedido pedido = doCliente(pedidoId, cpfDoChamador);
        SituacaoConcessao atual = processos.consultar(pedido.workflowId(), pedido.runId());
        if (atual.situacao() == Situacao.ENCERRADO && OFERTA_EXPIRADA.equals(atual.motivo())) {
            throw new OfertaExpiradaException();
        }
        exigir(atual, Situacao.OFERTA_DISPONIVEL);
        if (atual.oferta() != null && atual.oferta().validaAte().isBefore(relogio.instant())) {
            throw new OfertaExpiradaException();
        }
        processos.sinalizar(pedido.workflowId(), pedido.runId(), fluxo -> fluxo.aceite(new RespostaOferta(aceita)));
    }

    /** RF08. */
    public void informarNovaChave(UUID pedidoId, String chave, String cpfDoChamador) {
        Pedido pedido = doCliente(pedidoId, cpfDoChamador);
        exigir(processos.consultar(pedido.workflowId(), pedido.runId()), Situacao.AGUARDANDO_NOVA_CHAVE);
        processos.sinalizar(pedido.workflowId(), pedido.runId(), fluxo -> fluxo.novaChavePix(chave));
    }

    /** RF09: only before the signature. */
    public void cancelar(UUID pedidoId, String motivo, String cpfDoChamador) {
        Pedido pedido = doCliente(pedidoId, cpfDoChamador);
        SituacaoConcessao atual = processos.consultar(pedido.workflowId(), pedido.runId());
        if (!atual.situacao().cancelavel()) {
            throw new ConflitoException("O pedido está " + atual.situacao() + ": só é possível cancelar antes da assinatura.");
        }
        processos.sinalizar(pedido.workflowId(), pedido.runId(), fluxo -> fluxo.cancelar(motivo));
    }

    /** A fact reported by Crédito or Contratos becomes a signal to the process of that request. */
    public void receberAviso(Aviso aviso) {
        Pedido pedido = pedidos.porId(aviso.pedidoId())
                .orElseThrow(() -> new NaoEncontradoException("Pedido " + aviso.pedidoId() + " não encontrado."));
        switch (aviso.tipo()) {
            case DECISAO_ANALISTA -> processos.sinalizar(pedido.workflowId(), pedido.runId(),
                    fluxo -> fluxo.decisaoAnalista(new DecisaoAnalista(Boolean.TRUE.equals(aviso.aprovada()),
                            aviso.parecer())));
            case ASSINATURA_CONCLUIDA -> processos.sinalizar(pedido.workflowId(), pedido.runId(),
                    fluxo -> fluxo.assinaturaConcluida(aviso.envelopeId()));
        }
    }

    private void validar(NovoPedido novo, String cpfDoChamador) {
        if (!Cpf.valido(novo.cpf())) {
            throw new RegraVioladaException("CPF inválido.");
        }
        if (!hashDeCpf.de(novo.cpf()).equals(hashDeCpf.de(cpfDoChamador))) {
            throw new AcessoNegadoException("O pedido só pode ser feito pelo titular do CPF.");
        }
        if (!Limites.idadePermitida(novo.nascimento(), LocalDate.now(relogio.withZone(FUSO)))) {
            throw new RegraVioladaException("A idade precisa estar entre 18 e 75 anos.");
        }
    }

    /** RN02 is checked against the engine: a finished process frees the CPF even if nobody queried it. */
    private void encerrarPedidoAnteriorSeTerminou(String cpfHash) {
        pedidos.ativoDoCpf(cpfHash).ifPresent(anterior -> processos
                .consultarSePossivel(anterior.workflowId(), anterior.runId())
                .filter(situacao -> situacao.situacao().finalizada())
                .ifPresent(situacao -> pedidos.atualizarSituacao(anterior.id(), situacao.situacao(), relogio.instant())));
    }

    private Pedido doCliente(UUID pedidoId, String cpfDoChamador) {
        Pedido pedido = pedidos.porId(pedidoId)
                .orElseThrow(() -> new NaoEncontradoException("Pedido " + pedidoId + " não encontrado."));
        if (!pedido.cpfHash().equals(hashDeCpf.de(cpfDoChamador))) {
            throw new AcessoNegadoException("Este pedido pertence a outro cliente.");
        }
        return pedido;
    }

    private static void exigir(SituacaoConcessao atual, Situacao esperada) {
        if (atual.situacao() != esperada) {
            throw new ConflitoException("O pedido está " + atual.situacao() + ", e não " + esperada + ".");
        }
    }
}
