package br.pucminas.plateia.leitor;

import com.hazelcast.client.HazelcastClient;
import com.hazelcast.client.config.ClientConfig;
import com.hazelcast.core.HazelcastInstance;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
@ConditionalOnProperty(name = "plateia.leitor.executar", havingValue = "true", matchIfMissing = true)
public class ConfiguracaoLeitor {

    /** A plain client: the reader holds no partition, it only fills the units' grid. */
    @Bean(destroyMethod = "shutdown")
    HazelcastInstance clienteGrade(PropriedadesLeitor propriedades) {
        ClientConfig config = new ClientConfig();
        config.setClusterName(propriedades.nomeCluster());
        config.getNetworkConfig().setAddresses(propriedades.membros());
        config.getConnectionStrategyConfig().getConnectionRetryConfig().setClusterConnectTimeoutMillis(120_000);
        config.setProperty("hazelcast.logging.type", "slf4j");
        return HazelcastClient.newHazelcastClient(config);
    }

    @Bean
    CarregadorGrade carregadorGrade(JdbcTemplate jdbc, HazelcastInstance clienteGrade) {
        return new CarregadorGrade(jdbc, clienteGrade);
    }

    @Bean
    EsperaGravador esperaGravador(PropriedadesLeitor propriedades) {
        return new EsperaGravador(propriedades);
    }

    @Bean
    ExecucaoLeitor execucaoLeitor(EsperaGravador espera, CarregadorGrade carregador) {
        return new ExecucaoLeitor(espera, carregador);
    }
}
