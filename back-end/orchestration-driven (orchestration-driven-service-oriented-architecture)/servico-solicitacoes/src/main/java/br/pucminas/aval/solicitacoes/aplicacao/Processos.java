package br.pucminas.aval.solicitacoes.aplicacao;

import br.pucminas.aval.comum.erros.ConflitoException;
import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.fluxo.Concessao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import br.pucminas.aval.solicitacoes.SolicitacoesProperties;
import io.grpc.StatusRuntimeException;
import io.temporal.api.enums.v1.WorkflowIdReusePolicy;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowExecutionAlreadyStarted;
import io.temporal.client.WorkflowNotFoundException;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowServiceException;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Everything this service asks the engine: start, signal, query. Engine failures become the errors of section 16:
 * an id already running is 409, a closed process is 409, an unreachable engine is 503.
 */
@Component
public class Processos {

    private final WorkflowClient temporal;
    private final String fila;

    public Processos(WorkflowClient temporal, SolicitacoesProperties propriedades) {
        this.temporal = temporal;
        this.fila = propriedades.temporal().fila();
    }

    /** @return the run id of the new process */
    public String iniciar(String workflowId, PedidoConcessao pedido) {
        ConcessaoWorkflow fluxo = temporal.newWorkflowStub(ConcessaoWorkflow.class, WorkflowOptions.newBuilder()
                .setWorkflowId(workflowId)
                .setTaskQueue(fila)
                // A new request for the same CPF is allowed once the previous process has ended (RN02).
                .setWorkflowIdReusePolicy(WorkflowIdReusePolicy.WORKFLOW_ID_REUSE_POLICY_ALLOW_DUPLICATE)
                .build());
        try {
            return WorkflowClient.start(fluxo::executar, pedido).getRunId();
        } catch (WorkflowExecutionAlreadyStarted e) {
            throw new ConflitoException("Já existe um pedido em andamento para este CPF.");
        } catch (WorkflowServiceException | StatusRuntimeException e) {
            throw new IndisponivelException("O motor de orquestração não respondeu. Tente de novo em instantes.", e);
        }
    }

    public SituacaoConcessao consultar(String workflowId, String runId) {
        try {
            return fluxo(workflowId, runId).situacao();
        } catch (WorkflowNotFoundException e) {
            throw new ConflitoException("O processo deste pedido não existe mais no motor.");
        } catch (RuntimeException e) {
            throw new IndisponivelException("Não foi possível consultar o processo agora.", e);
        }
    }

    public Optional<SituacaoConcessao> consultarSePossivel(String workflowId, String runId) {
        try {
            return Optional.of(consultar(workflowId, runId));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    public void sinalizar(String workflowId, String runId, Consumer<ConcessaoWorkflow> sinal) {
        try {
            sinal.accept(fluxo(workflowId, runId));
        } catch (WorkflowNotFoundException e) {
            throw new ConflitoException("O processo deste pedido já terminou.");
        } catch (WorkflowServiceException | StatusRuntimeException e) {
            throw new IndisponivelException("O motor de orquestração não respondeu. Tente de novo em instantes.", e);
        }
    }

    public static String idDoFluxo(String hashDoCpf) {
        return Concessao.idDoFluxo(hashDoCpf);
    }

    private ConcessaoWorkflow fluxo(String workflowId, String runId) {
        return temporal.newWorkflowStub(ConcessaoWorkflow.class, workflowId, Optional.ofNullable(runId));
    }
}
