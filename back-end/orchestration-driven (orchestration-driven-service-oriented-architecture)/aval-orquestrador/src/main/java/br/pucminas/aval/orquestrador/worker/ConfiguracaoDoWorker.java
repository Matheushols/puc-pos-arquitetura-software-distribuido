package br.pucminas.aval.orquestrador.worker;

import br.pucminas.aval.comum.http.ClienteInterno;
import br.pucminas.aval.fluxo.CodecCifrado;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.orquestrador.atividades.http.ClientesAtividadesHttp;
import br.pucminas.aval.orquestrador.atividades.http.ContratosAtividadesHttp;
import br.pucminas.aval.orquestrador.atividades.http.CreditoAtividadesHttp;
import br.pucminas.aval.orquestrador.atividades.http.InfraAtividadesHttp;
import br.pucminas.aval.orquestrador.atividades.http.PagamentosAtividadesHttp;
import br.pucminas.aval.orquestrador.atividades.http.SimuladorAtividadesHttp;
import br.pucminas.aval.orquestrador.fluxo.ConcessaoWorkflowImpl;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import io.temporal.worker.Worker;
import io.temporal.worker.WorkerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * The worker polls the "concessao" queue: it receives tasks instead of HTTP calls, so it publishes no port and more
 * capacity is just more replicas (section 19.2).
 */
@Configuration
class ConfiguracaoDoWorker {

    @Bean(destroyMethod = "shutdown")
    WorkflowServiceStubs servicoTemporal(OrquestradorProperties propriedades) {
        return WorkflowServiceStubs.newServiceStubs(WorkflowServiceStubsOptions.newBuilder()
                .setTarget(propriedades.temporal().endereco())
                .build());
    }

    @Bean
    WorkflowClient clienteTemporal(WorkflowServiceStubs servico, OrquestradorProperties propriedades) {
        return WorkflowClient.newInstance(servico, WorkflowClientOptions.newBuilder()
                .setNamespace(propriedades.temporal().namespace())
                .setDataConverter(CodecCifrado.conversor(propriedades.temporal().segredo()))
                .build());
    }

    @Bean
    WorkerFactory fabricaDeWorkers(WorkflowClient cliente, OrquestradorProperties propriedades) {
        WorkerFactory fabrica = WorkerFactory.newInstance(cliente);
        Worker worker = fabrica.newWorker(propriedades.temporal().fila());
        worker.registerWorkflowImplementationFactory(ConcessaoWorkflow.class,
                () -> new ConcessaoWorkflowImpl(propriedades.prazos(), propriedades.atividades()));
        registrarAtividades(worker, propriedades.servicos());
        return fabrica;
    }

    static void registrarAtividades(Worker worker, OrquestradorProperties.Servicos servicos) {
        worker.registerActivitiesImplementations(
                new ClientesAtividadesHttp(cliente(servicos.clientes(), servicos)),
                new CreditoAtividadesHttp(cliente(servicos.credito(), servicos)),
                new SimuladorAtividadesHttp(cliente(servicos.simulador(), servicos)),
                new PagamentosAtividadesHttp(cliente(servicos.pagamentos(), servicos)),
                new ContratosAtividadesHttp(cliente(servicos.contratos(), servicos)),
                new InfraAtividadesHttp(cliente(servicos.infra(), servicos)));
    }

    private static RestClient cliente(String url, OrquestradorProperties.Servicos servicos) {
        return ClienteInterno.para(url, servicos.chave(), servicos.tempoLimite());
    }

    @Bean
    CicloDoWorker cicloDoWorker(WorkerFactory fabrica) {
        return new CicloDoWorker(fabrica);
    }
}
