package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.fluxo.Concessao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.DecisaoAnalista;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.ResultadoConcessao;
import br.pucminas.aval.fluxo.Situacao;
import br.pucminas.aval.fluxo.SituacaoConcessao;
import br.pucminas.aval.orquestrador.atividades.CreditoAtividades;
import io.temporal.activity.ActivityOptions;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.common.WorkflowExecutionHistory;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.testing.WorkflowReplayer;
import io.temporal.worker.Worker;
import io.temporal.workflow.Workflow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * T20, the safety net of section 9.4: a recorded history must replay on the code about to be published. A change in
 * the order of the steps without {@code Workflow.getVersion} is caught here, before it reaches processes in flight.
 */
@Timeout(60)
class ReplayTest {

    TestWorkflowEnvironment ambiente;

    @BeforeEach
    void iniciar() {
        ambiente = TestWorkflowEnvironment.newInstance();
        Worker worker = ambiente.newWorker(Concessao.FILA);
        worker.registerWorkflowImplementationTypes(ConcessaoWorkflowImpl.class);
        worker.registerActivitiesImplementations(new ServicosFalsos());
        ambiente.start();
    }

    @AfterEach
    void parar() {
        ambiente.close();
    }

    @Test
    void historicoGravadoReexecutaNoCodigoAtual() throws Exception {
        WorkflowExecutionHistory historico = processoConcluido();
        WorkflowReplayer.replayWorkflowExecution(historico, ConcessaoWorkflowImpl.class);
    }

    @Test
    void t20MudancaDeOrdemSemVersaoQuebraOReplay() throws Exception {
        WorkflowExecutionHistory historico = processoConcluido();
        assertThatThrownBy(() -> WorkflowReplayer.replayWorkflowExecution(historico, FluxoQueComecaPeloBiro.class))
                .hasMessageContaining("NonDeterministicException")
                .hasMessageContaining("ConsultarBiro");
    }

    private WorkflowExecutionHistory processoConcluido() throws InterruptedException {
        ConcessaoWorkflow fluxo = ambiente.getWorkflowClient().newWorkflowStub(ConcessaoWorkflow.class,
                WorkflowOptions.newBuilder().setTaskQueue(Concessao.FILA).setWorkflowId("concessao-replay").build());
        WorkflowClient.start(fluxo::executar, new PedidoConcessao(UUID.randomUUID(),
                new DadosCliente("12345670240", "Lucas Andrade", LocalDate.of(1992, 3, 10), "l@x.com", "31"),
                new BigDecimal("10000.00"), 12, new BigDecimal("4200.00"), "lucas@ok"));
        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        fluxo.aceite(new RespostaOferta(true));
        aguardar(fluxo, Situacao.AGUARDANDO_ASSINATURA);
        fluxo.assinaturaConcluida("env-1");
        assertThat(WorkflowStub.fromTyped(fluxo).getResult(ResultadoConcessao.class).situacao())
                .isEqualTo(Situacao.CONCLUIDO);
        return ambiente.getWorkflowClient().fetchHistory("concessao-replay");
    }

    private static void aguardar(ConcessaoWorkflow fluxo, Situacao esperada) throws InterruptedException {
        long limite = System.currentTimeMillis() + 15_000;
        while (fluxo.situacao().situacao() != esperada && System.currentTimeMillis() < limite) {
            Thread.sleep(20);
        }
        assertThat(fluxo.situacao().situacao()).isEqualTo(esperada);
    }

    /** A "v2" that queries the bureau before registering the customer, published without a version marker. */
    public static class FluxoQueComecaPeloBiro implements ConcessaoWorkflow {

        private final CreditoAtividades credito = Workflow.newActivityStub(CreditoAtividades.class,
                ActivityOptions.newBuilder().setStartToCloseTimeout(Duration.ofSeconds(10)).build());

        @Override
        public ResultadoConcessao executar(PedidoConcessao pedido) {
            credito.consultarBiro(new ConsultaBiro(pedido.pedidoId(), pedido.cliente().cpf()));
            return new ResultadoConcessao(Situacao.RECUSADO, "v2", null);
        }

        @Override
        public void decisaoAnalista(DecisaoAnalista decisao) {
        }

        @Override
        public void aceite(RespostaOferta resposta) {
        }

        @Override
        public void assinaturaConcluida(String envelopeId) {
        }

        @Override
        public void novaChavePix(String chave) {
        }

        @Override
        public void cancelar(String motivo) {
        }

        @Override
        public SituacaoConcessao situacao() {
            return null;
        }
    }
}
