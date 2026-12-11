package br.pucminas.aval.solicitacoes.api;

import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.DecisaoAnalista;
import br.pucminas.aval.fluxo.Etapa;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.ResultadoConcessao;
import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import io.temporal.workflow.Workflow;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A stand-in for the orchestrator's flow, with only the states the business service reacts to: requests above twice
 * the income wait for the analyst; the offer waits 72 hours; the signature ends the process.
 */
public class FluxoFalso implements ConcessaoWorkflow {

    private Situacao situacao = Situacao.EM_ANALISE;
    private String motivo;
    private Oferta oferta;
    private final List<Etapa> etapas = new ArrayList<>();
    private DecisaoAnalista decisao;
    private RespostaOferta resposta;
    private boolean assinado;
    private String cancelamento;

    @Override
    public ResultadoConcessao executar(PedidoConcessao pedido) {
        mudar(Situacao.EM_ANALISE, null);
        if (pedido.valor().compareTo(pedido.renda().multiply(BigDecimal.TWO)) > 0) {
            mudar(Situacao.ANALISE_MANUAL, "Valor maior que 2 vezes a renda");
            Workflow.await(() -> decisao != null || cancelamento != null);
            if (cancelamento != null) {
                return fim(Situacao.CANCELADO, "Cancelado pelo cliente");
            }
            if (!decisao.aprovada()) {
                return fim(Situacao.RECUSADO, "Recusado na análise de crédito");
            }
        }
        Instant agora = Instant.ofEpochMilli(Workflow.currentTimeMillis());
        oferta = new Oferta(pedido.valor(), new BigDecimal("0.0349"), new BigDecimal("0.5093"), pedido.prazoMeses(),
                new BigDecimal("1034.23"), new BigDecimal("1034.26"), new BigDecimal("210.12"),
                new BigDecimal("9789.88"), new BigDecimal("12410.79"), new BigDecimal("2410.79"),
                new BigDecimal("0.0380"), new BigDecimal("0.5651"), null, agora.plus(Duration.ofHours(72)));
        mudar(Situacao.OFERTA_DISPONIVEL, null);
        if (!Workflow.await(Duration.ofHours(72), () -> resposta != null || cancelamento != null)) {
            return fim(Situacao.ENCERRADO, "Oferta expirada");
        }
        if (cancelamento != null) {
            return fim(Situacao.CANCELADO, "Cancelado pelo cliente");
        }
        mudar(Situacao.AGUARDANDO_ASSINATURA, null);
        Workflow.await(() -> assinado || cancelamento != null);
        return assinado ? fim(Situacao.CONCLUIDO, null) : fim(Situacao.CANCELADO, "Cancelado pelo cliente");
    }

    private ResultadoConcessao fim(Situacao final_, String razao) {
        mudar(final_, razao);
        return new ResultadoConcessao(final_, razao, null);
    }

    private void mudar(Situacao nova, String razao) {
        situacao = nova;
        motivo = razao;
        etapas.add(new Etapa(nova, razao, Instant.ofEpochMilli(Workflow.currentTimeMillis())));
    }

    @Override
    public void decisaoAnalista(DecisaoAnalista decisao) {
        this.decisao = decisao;
    }

    @Override
    public void aceite(RespostaOferta resposta) {
        this.resposta = resposta;
    }

    @Override
    public void assinaturaConcluida(String envelopeId) {
        assinado = true;
    }

    @Override
    public void novaChavePix(String chave) {
    }

    @Override
    public void cancelar(String motivo) {
        cancelamento = motivo == null ? "" : motivo;
    }

    @Override
    public SituacaoConcessao situacao() {
        return new SituacaoConcessao(situacao, motivo, null, oferta, null, List.copyOf(etapas));
    }
}
