package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.fluxo.Concessao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.fluxo.PedidoConcessao;
import br.pucminas.aval.fluxo.RespostaOferta;
import br.pucminas.aval.fluxo.ResultadoConcessao;
import br.pucminas.aval.fluxo.Situacao;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import io.temporal.client.WorkflowStub;
import io.temporal.testing.TestEnvironmentOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactoryOptions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T15. With no workflow cache, the worker keeps nothing in memory between tasks: every signal and every finished
 * activity makes it rebuild the flow from the history, exactly what a restarted orchestrator does (section 15.6).
 * The steps with effect still run once each.
 */
@Timeout(60)
class ReinicioDoOrquestradorTest {

    TestWorkflowEnvironment ambiente;
    ServicosFalsos servicos = new ServicosFalsos();

    @BeforeEach
    void iniciar() {
        ambiente = TestWorkflowEnvironment.newInstance(TestEnvironmentOptions.newBuilder()
                .setInitialTime(ConcessaoWorkflowTest.SEGUNDA_09H12)
                .setWorkerFactoryOptions(WorkerFactoryOptions.newBuilder().setWorkflowCacheSize(0).build())
                .build());
        Worker worker = ambiente.newWorker(Concessao.FILA);
        worker.registerWorkflowImplementationFactory(ConcessaoWorkflow.class, ConcessaoWorkflowImpl::new);
        worker.registerActivitiesImplementations(servicos);
        ambiente.start();
    }

    @AfterEach
    void parar() {
        ambiente.close();
    }

    @Test
    void t15CadaTarefaRefazOEstadoPeloHistoricoSemRepetirPassos() throws InterruptedException {
        ConcessaoWorkflow fluxo = ambiente.getWorkflowClient().newWorkflowStub(ConcessaoWorkflow.class,
                WorkflowOptions.newBuilder().setTaskQueue(Concessao.FILA).setWorkflowId("concessao-t15").build());
        WorkflowClient.start(fluxo::executar, new PedidoConcessao(UUID.randomUUID(),
                new DadosCliente("12345670240", "Lucas Andrade", LocalDate.of(1992, 3, 10), "l@x.com", "31"),
                new BigDecimal("10000.00"), 12, new BigDecimal("4200.00"), "lucas@ok"));

        aguardar(fluxo, Situacao.OFERTA_DISPONIVEL);
        fluxo.aceite(new RespostaOferta(true));
        aguardar(fluxo, Situacao.AGUARDANDO_ASSINATURA);
        fluxo.assinaturaConcluida("env-1");
        ResultadoConcessao resultado = WorkflowStub.fromTyped(fluxo).getResult(ResultadoConcessao.class);

        assertThat(resultado.situacao()).isEqualTo(Situacao.CONCLUIDO);
        for (String passo : new String[]{"cadastrar", "reservarCaixa", "gerarContrato", "enviarParaAssinatura",
                "depositarPix", "ativarComCronograma"}) {
            assertThat(servicos.vezes(passo)).as(passo).isOne();
        }
    }

    private static void aguardar(ConcessaoWorkflow fluxo, Situacao esperada) throws InterruptedException {
        long limite = System.currentTimeMillis() + 15_000;
        while (fluxo.situacao().situacao() != esperada && System.currentTimeMillis() < limite) {
            Thread.sleep(20);
        }
        assertThat(fluxo.situacao().situacao()).isEqualTo(esperada);
    }
}
