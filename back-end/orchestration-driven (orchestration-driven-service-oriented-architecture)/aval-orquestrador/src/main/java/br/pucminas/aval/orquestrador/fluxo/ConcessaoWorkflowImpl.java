package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.contratos.Ativacao;
import br.pucminas.aval.api.contratos.ContratoGerado;
import br.pucminas.aval.api.contratos.NovoContrato;
import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import br.pucminas.aval.api.credito.ResultadoPolitica;
import br.pucminas.aval.api.infra.Notificacao;
import br.pucminas.aval.api.infra.RegistroAuditoria;
import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.NovaReserva;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.api.pagamentos.StatusPix;
import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Simulacao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.DecisaoAnalista;
import br.pucminas.aval.fluxo.Etapa;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.ResultadoConcessao;
import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import br.pucminas.aval.orquestrador.atividades.ClientesAtividades;
import br.pucminas.aval.orquestrador.atividades.ContratosAtividades;
import br.pucminas.aval.orquestrador.atividades.CreditoAtividades;
import br.pucminas.aval.orquestrador.atividades.InfraAtividades;
import br.pucminas.aval.orquestrador.atividades.PagamentosAtividades;
import br.pucminas.aval.orquestrador.atividades.SimuladorAtividades;
import io.temporal.failure.ActivityFailure;
import io.temporal.workflow.Saga;
import io.temporal.workflow.Workflow;
import org.slf4j.Logger;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The sequence and the path decisions, and nothing else (section 8.3): no credit rule, interest calculation or contract
 * format lives here. Every effect on the world is an activity, and time comes only from {@link Workflow}, so the
 * engine can rebuild this object from the history (replay) after a restart.
 */
public class ConcessaoWorkflowImpl implements ConcessaoWorkflow {

    private static final Logger LOG = Workflow.getLogger(ConcessaoWorkflowImpl.class);
    private static final String ATOR = "orquestrador";

    private final Prazos prazos;
    private final ClientesAtividades clientes;
    private final CreditoAtividades credito;
    private final SimuladorAtividades simulador;
    private final PagamentosAtividades pagamentos;
    private final ContratosAtividades contratos;
    private final InfraAtividades infra;
    private final PagamentosAtividades compensacoesDePagamentos;
    private final ContratosAtividades compensacoesDeContratos;
    /** After the PIX nothing is compensated: those calls are retried until they work (section 10.3). */
    private final ContratosAtividades contratosAposOPix;
    private final SimuladorAtividades simuladorAposOPix;

    private PedidoConcessao pedido;
    private Situacao situacao = Situacao.EM_ANALISE;
    private String motivo;
    private UUID clienteId;
    private Oferta oferta;
    private Instant prazo;
    private final List<Etapa> etapas = new ArrayList<>();
    private int avisosEnviados;
    private boolean pixPago;

    private DecisaoAnalista decisaoAnalista;
    private RespostaOferta resposta;
    private boolean assinado;
    private String novaChave;
    private String cancelamento;

    /** Used by the replay tests, which need a no-argument constructor: the defaults of sections 5 and 9.3. */
    public ConcessaoWorkflowImpl() {
        this(Prazos.PADRAO, PoliticasDeTentativa.PADRAO);
    }

    public ConcessaoWorkflowImpl(Prazos prazos, PoliticasDeTentativa politicas) {
        this.prazos = prazos;
        var padrao = politicas.padrao().opcoes();
        var dinheiro = politicas.dinheiro().opcoes();
        var compensacao = politicas.compensacao().opcoes();
        this.clientes = Workflow.newActivityStub(ClientesAtividades.class, padrao);
        this.credito = Workflow.newActivityStub(CreditoAtividades.class, padrao);
        this.simulador = Workflow.newActivityStub(SimuladorAtividades.class, padrao);
        this.infra = Workflow.newActivityStub(InfraAtividades.class, padrao);
        this.contratos = Workflow.newActivityStub(ContratosAtividades.class, padrao);
        this.pagamentos = Workflow.newActivityStub(PagamentosAtividades.class, dinheiro);
        this.compensacoesDePagamentos = Workflow.newActivityStub(PagamentosAtividades.class, compensacao);
        this.compensacoesDeContratos = Workflow.newActivityStub(ContratosAtividades.class, compensacao);
        this.contratosAposOPix = compensacoesDeContratos;
        this.simuladorAposOPix = Workflow.newActivityStub(SimuladorAtividades.class, compensacao);
    }

    @Override
    public ResultadoConcessao executar(PedidoConcessao pedido) {
        this.pedido = pedido;
        registrarEtapa(Situacao.EM_ANALISE, "Pedido recebido");
        Saga saga = new Saga(new Saga.Options.Builder().setParallelCompensation(false).build());
        try {
            return conceder(saga);
        } catch (ActivityFailure falha) {
            if (pixPago) {
                // Unreachable with unlimited retries; if it ever happens, the process fails visibly instead of undoing.
                throw falha;
            }
            LOG.warn("Passo com falha definitiva: {}", falha.getMessage());
            compensar(saga, "Falha técnica em " + falha.getActivityType());
            return encerrar(Situacao.CANCELADO, "Falha técnica: não foi possível concluir o pedido",
                    Mensagens.canceladoSemCobranca());
        }
    }

    private ResultadoConcessao conceder(Saga saga) {
        clienteId = clientes.cadastrar(pedido.cliente()).clienteId();
        notificar(Mensagens.recebido());
        if (!clientes.verificarIdentidade(clienteId).aprovada()) {
            return recusar("Identidade não confirmada");
        }

        DecisaoPolitica decisao = avaliarCredito();
        if (decisao.resultado() == ResultadoPolitica.RECUSAR) {
            return recusar(String.join("; ", decisao.motivos()));
        }
        if (decisao.resultado() == ResultadoPolitica.MANUAL) {
            ResultadoConcessao semAprovacao = esperarAnalista(decisao);
            if (semAprovacao != null) {
                return semAprovacao;
            }
        }

        ResultadoConcessao semAceite = ofertarEEsperarAceite(decisao);
        if (semAceite != null) {
            return semAceite;
        }

        UUID contratoId = formalizar(saga);
        if (!esperar(prazos.assinatura(), () -> assinado || cancelamento != null) || !assinado) {
            String razao = cancelamento != null ? "Cancelado pelo cliente" : "Prazo de assinatura esgotado";
            compensar(saga, razao);
            return encerrar(Situacao.CANCELADO, razao, Mensagens.canceladoSemCobranca());
        }
        auditar("ASSINATURA", "Contrato assinado pelo cliente", "cliente");

        if (!depositar()) {
            compensar(saga, "Depósito não realizado");
            return encerrar(Situacao.CANCELADO, "Depósito não realizado: nenhuma chave PIX válida no prazo",
                    Mensagens.canceladoSemCobranca());
        }
        return concluir(contratoId, decisao);
    }

    /** Bureau, anti-fraud and policy. An unavailable bureau does not stop the request: the analyst decides. */
    private DecisaoPolitica avaliarCredito() {
        ResultadoBiro biro;
        try {
            biro = credito.consultarBiro(new ConsultaBiro(pedido.pedidoId(), pedido.cliente().cpf()));
        } catch (ActivityFailure falha) {
            biro = ResultadoBiro.indisponivel();
        }
        ResultadoFraude fraude = credito.avaliarFraude(new AvaliacaoFraude(pedido.pedidoId(), pedido.cliente().cpf(),
                pedido.valor(), pedido.renda(), pedido.chavePix()));
        DecisaoPolitica decisao = credito.aplicarPolitica(new EntradaPolitica(pedido.pedidoId(), pedido.valor(),
                pedido.prazoMeses(), pedido.renda(), biro, fraude.nivel()));
        auditar("POLITICA", decisao.resultado() + " (política " + decisao.versaoPolitica() + "): "
                + String.join("; ", decisao.motivos()), ATOR);
        return decisao;
    }

    /** RN06 and RN07. Returns the end of the process, or null when the analyst approved. */
    private ResultadoConcessao esperarAnalista(DecisaoPolitica decisao) {
        credito.abrirAnaliseManual(new AberturaAnalise(pedido.pedidoId(), pedido.cliente().cpf(), pedido.valor(),
                pedido.renda(), decisao.motivos()));
        mudarPara(Situacao.ANALISE_MANUAL, String.join("; ", decisao.motivos()), prazos.analiseManual());
        notificar(Mensagens.emAnaliseManual());
        boolean chegou = esperar(prazos.analiseManual(), () -> decisaoAnalista != null || cancelamento != null);
        if (cancelamento != null && decisaoAnalista == null) {
            credito.expirarAnaliseManual(pedido.pedidoId());
            return cancelarSemEfeitos();
        }
        if (!chegou) {
            credito.expirarAnaliseManual(pedido.pedidoId());
            return recusar("Não foi possível concluir a análise");
        }
        auditar("ANALISE", (decisaoAnalista.aprovada() ? "Aprovado: " : "Recusado: ") + decisaoAnalista.parecer(),
                "analista");
        return decisaoAnalista.aprovada() ? null : recusar("Recusado na análise de crédito");
    }

    /** RN11. Returns the end of the process, or null when the customer accepted. */
    private ResultadoConcessao ofertarEEsperarAceite(DecisaoPolitica decisao) {
        Simulacao simulacao = simulador.calcularOferta(new ParametrosOferta(decisao.valorMaximo(), pedido.prazoMeses(),
                decisao.taxaMensal(), hoje()));
        oferta = simulacao.oferta().comValidade(agora().plus(prazos.aceiteOferta()));
        mudarPara(Situacao.OFERTA_DISPONIVEL, null, prazos.aceiteOferta());
        notificar(Mensagens.ofertaDisponivel(oferta));

        boolean respondeu = esperar(prazos.aceiteOferta(), () -> resposta != null || cancelamento != null);
        if (cancelamento != null && resposta == null) {
            return cancelarSemEfeitos();
        }
        if (!respondeu) {
            return encerrar(Situacao.ENCERRADO, "Oferta expirada", Mensagens.encerrado("a oferta expirou"));
        }
        if (!resposta.aceita()) {
            return encerrar(Situacao.ENCERRADO, "Oferta recusada pelo cliente", Mensagens.encerrado("oferta recusada"));
        }
        auditar("ACEITE", "Oferta aceita", "cliente");
        return null;
    }

    /**
     * Steps 4 to 6 of the saga. Each compensation is registered before its step: if the step succeeded in the service
     * but the answer was lost, the compensation still runs, and the services accept it in any order (section 10.4).
     */
    private UUID formalizar(Saga saga) {
        UUID pedidoId = pedido.pedidoId();
        saga.addCompensation(compensacoesDePagamentos::liberarCaixa, pedidoId);
        pagamentos.reservarCaixa(new NovaReserva(pedidoId, oferta.valorSolicitado()));

        saga.addCompensation(compensacoesDeContratos::cancelarContrato, pedidoId);
        ContratoGerado contrato = contratos.gerarContrato(new NovoContrato(pedidoId, clienteId, oferta));

        saga.addCompensation(compensacoesDeContratos::cancelarEnvelope, pedidoId);
        contratos.enviarParaAssinatura(pedidoId);

        mudarPara(Situacao.AGUARDANDO_ASSINATURA, null, prazos.assinatura());
        notificar(Mensagens.assineOContrato(prazo));
        return contrato.contratoId();
    }

    /**
     * RN15. A definitive failure, or a temporary one that outlived every retry, opens the wait for a new key. Each key
     * gets its own idempotency key ({pedidoId}:pix:n): the same key never pays twice.
     */
    private boolean depositar() {
        mudarPara(Situacao.DEPOSITANDO, null, null);
        String chave = pedido.chavePix();
        for (int tentativa = 1; ; tentativa++) {
            ResultadoPix pix = tentarPix(chave, tentativa);
            if (pix.pago()) {
                pixPago = true;
                auditar("PIX", "Pago " + oferta.valorLiberado().toPlainString() + " (" + pix.idFimAFim() + ")", ATOR);
                return true;
            }
            auditar("PIX", "Falha: " + pix.motivo(), ATOR);
            novaChave = null;
            mudarPara(Situacao.AGUARDANDO_NOVA_CHAVE, pix.motivo(), prazos.novaChavePix());
            notificar(Mensagens.atualizeAChavePix(prazo));
            if (!esperar(prazos.novaChavePix(), () -> novaChave != null)) {
                return false;
            }
            chave = novaChave;
            mudarPara(Situacao.DEPOSITANDO, null, null);
        }
    }

    private ResultadoPix tentarPix(String chave, int tentativa) {
        try {
            return pagamentos.depositarPix(new Deposito(pedido.pedidoId(), pedido.cliente().cpf(), chave,
                    oferta.valorLiberado()), tentativa);
        } catch (ActivityFailure falha) {
            return new ResultadoPix(StatusPix.FALHA_DEFINITIVA, null, "Provedor PIX indisponível");
        }
    }

    /** Past the point of no return: the schedule counts from the real release day (RN12, RN17). */
    private ResultadoConcessao concluir(UUID contratoId, DecisaoPolitica decisao) {
        LocalDate liberacao = hoje();
        Simulacao cronograma = simuladorAposOPix.calcularOferta(new ParametrosOferta(oferta.valorSolicitado(),
                pedido.prazoMeses(), decisao.taxaMensal(), liberacao));
        contratosAposOPix.ativarComCronograma(pedido.pedidoId(), new Ativacao(liberacao, cronograma.cronograma()));
        auditar("CONCLUSAO", "Contrato ativo; 1ª parcela em " + cronograma.cronograma().getFirst().vencimento(), ATOR);
        mudarPara(Situacao.CONCLUIDO, null, null);
        notificar(Mensagens.dinheiroNaConta(oferta.valorLiberado()));
        return new ResultadoConcessao(Situacao.CONCLUIDO, null, contratoId);
    }

    /** The compensations run in the reverse order of registration and are retried without limit. */
    private void compensar(Saga saga, String razao) {
        auditar("COMPENSACAO", "Início: " + razao, ATOR);
        saga.compensate();
        auditar("COMPENSACAO", "Concluída: caixa liberado, contrato e envelope cancelados", ATOR);
    }

    private ResultadoConcessao recusar(String razao) {
        auditar("RECUSA", razao, ATOR);
        return encerrar(Situacao.RECUSADO, razao, Mensagens.recusado());
    }

    private ResultadoConcessao cancelarSemEfeitos() {
        return encerrar(Situacao.CANCELADO, "Cancelado pelo cliente: " + cancelamento, Mensagens.canceladoSemCobranca());
    }

    private ResultadoConcessao encerrar(Situacao fim, String razao, String mensagem) {
        mudarPara(fim, razao, null);
        notificar(mensagem);
        return new ResultadoConcessao(fim, razao, null);
    }

    /** A durable timer: the process sleeps without holding a thread or a connection until the condition or the deadline. */
    private boolean esperar(Duration limite, Supplier<Boolean> condicao) {
        return Workflow.await(limite, condicao::get);
    }

    private void mudarPara(Situacao nova, String razao, Duration espera) {
        situacao = nova;
        motivo = razao;
        prazo = espera == null ? null : agora().plus(espera);
        registrarEtapa(nova, razao);
    }

    private void registrarEtapa(Situacao nova, String descricao) {
        etapas.add(new Etapa(nova, descricao == null ? nova.descricao() : descricao, agora()));
    }

    /** Infrastructure is an operational concern: a notice that cannot go out does not undo a loan. */
    private void notificar(String mensagem) {
        String chave = pedido.pedidoId() + ":aviso:" + (++avisosEnviados);
        try {
            infra.notificar(new Notificacao(clienteId, pedido.pedidoId(), mensagem), chave);
        } catch (ActivityFailure falha) {
            LOG.warn("Notificação {} não enviada", chave);
        }
    }

    private void auditar(String passo, String detalhe, String ator) {
        String chave = pedido.pedidoId() + ":auditoria:" + etapas.size() + ":" + passo + ":" + (++avisosEnviados);
        try {
            infra.auditar(new RegistroAuditoria(pedido.pedidoId(), passo, detalhe, ator), chave);
        } catch (ActivityFailure falha) {
            LOG.warn("Auditoria {} não registrada", chave);
        }
    }

    private static Instant agora() {
        return Instant.ofEpochMilli(Workflow.currentTimeMillis());
    }

    private static LocalDate hoje() {
        return LocalDate.ofInstant(agora(), Mensagens.FUSO);
    }

    @Override
    public void decisaoAnalista(DecisaoAnalista decisao) {
        if (situacao == Situacao.ANALISE_MANUAL && decisaoAnalista == null) {
            decisaoAnalista = decisao;
        }
    }

    @Override
    public void aceite(RespostaOferta resposta) {
        if (situacao == Situacao.OFERTA_DISPONIVEL && this.resposta == null) {
            this.resposta = resposta;
        }
    }

    @Override
    public void assinaturaConcluida(String envelopeId) {
        assinado = true;
    }

    @Override
    public void novaChavePix(String chave) {
        if (situacao == Situacao.AGUARDANDO_NOVA_CHAVE) {
            novaChave = chave;
        }
    }

    @Override
    public void cancelar(String motivo) {
        if (situacao.cancelavel() && !assinado && cancelamento == null) {
            cancelamento = motivo == null || motivo.isBlank() ? "sem motivo informado" : motivo;
        }
    }

    @Override
    public SituacaoConcessao situacao() {
        return new SituacaoConcessao(situacao, motivo, clienteId, oferta, prazo, List.copyOf(etapas));
    }
}
