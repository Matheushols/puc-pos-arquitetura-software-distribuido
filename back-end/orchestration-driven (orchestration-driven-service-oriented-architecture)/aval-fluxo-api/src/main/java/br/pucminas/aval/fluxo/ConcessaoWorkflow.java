package br.pucminas.aval.fluxo;

import io.temporal.workflow.QueryMethod;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

/**
 * The loan granting process (section 8.3). Signals deliver what happens outside while it runs; the query answers the
 * app without changing anything.
 */
@WorkflowInterface
public interface ConcessaoWorkflow {

    @WorkflowMethod
    ResultadoConcessao executar(PedidoConcessao pedido);

    @SignalMethod
    void decisaoAnalista(DecisaoAnalista decisao);

    @SignalMethod
    void aceite(RespostaOferta resposta);

    @SignalMethod
    void assinaturaConcluida(String envelopeId);

    @SignalMethod
    void novaChavePix(String chave);

    @SignalMethod
    void cancelar(String motivo);

    @QueryMethod
    SituacaoConcessao situacao();
}
