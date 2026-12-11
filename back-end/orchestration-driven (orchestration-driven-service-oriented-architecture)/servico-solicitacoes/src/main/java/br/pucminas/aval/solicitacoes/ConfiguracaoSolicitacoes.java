package br.pucminas.aval.solicitacoes;

import br.pucminas.aval.comum.seguranca.HashDeCpf;
import br.pucminas.aval.fluxo.CodecCifrado;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** The business service only starts processes, signals them and queries them: it runs no flow code. */
@Configuration
class ConfiguracaoSolicitacoes {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    HashDeCpf hashDeCpf(SolicitacoesProperties propriedades) {
        return new HashDeCpf(propriedades.segredoCpf());
    }

    @Bean
    @ConditionalOnMissingBean
    WorkflowClient clienteTemporal(SolicitacoesProperties propriedades) {
        var servico = WorkflowServiceStubs.newServiceStubs(WorkflowServiceStubsOptions.newBuilder()
                .setTarget(propriedades.temporal().endereco())
                .build());
        return WorkflowClient.newInstance(servico, WorkflowClientOptions.newBuilder()
                .setNamespace(propriedades.temporal().namespace())
                .setDataConverter(CodecCifrado.conversor(propriedades.temporal().segredo()))
                .build());
    }
}
