package br.pucminas.rotaviva.plataforma;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import br.pucminas.rotaviva.plataforma.erros.TradutorDeExcecoes;
import br.pucminas.rotaviva.plataforma.grpc.FabricaDeCanais;
import br.pucminas.rotaviva.plataforma.grpc.IndicadorDeSaudeGrpc;
import br.pucminas.rotaviva.plataforma.grpc.PropriedadesGrpc;
import br.pucminas.rotaviva.plataforma.grpc.ServidorGrpc;
import br.pucminas.rotaviva.plataforma.rastreamento.InterceptorDeRastreamento;
import br.pucminas.rotaviva.plataforma.seguranca.InterceptorDeIdentidade;
import br.pucminas.rotaviva.plataforma.seguranca.PropriedadesSeguranca;
import br.pucminas.rotaviva.plataforma.seguranca.TabelaDeTokens;
import io.grpc.BindableService;
import io.grpc.protobuf.services.HealthStatusManager;

/** Every service gets the gRPC server with its gRPC beans, the channel factory and a clock. */
@AutoConfiguration
@EnableConfigurationProperties({ PropriedadesGrpc.class, PropriedadesSeguranca.class })
public class ConfiguracaoDaPlataforma {

    @Bean
    @ConditionalOnMissingBean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    HealthStatusManager saudeGrpc() {
        return new HealthStatusManager();
    }

    @Bean
    InterceptorDeIdentidade interceptorDeIdentidade(PropriedadesGrpc grpc, PropriedadesSeguranca seguranca) {
        return new InterceptorDeIdentidade(grpc.tls().ativo(), seguranca.servicosConfiaveis(),
                TabelaDeTokens.ler(seguranca.tokens()));
    }

    @Bean
    ServidorGrpc servidorGrpc(PropriedadesGrpc propriedades, ObjectProvider<BindableService> servicos,
            InterceptorDeIdentidade identidade, HealthStatusManager saude) {
        // Trace first, then identity, and the exception translator closest to the service method.
        return new ServidorGrpc(propriedades, servicos.orderedStream().toList(),
                List.of(new InterceptorDeRastreamento(), identidade, new TradutorDeExcecoes()), saude);
    }

    @Bean
    IndicadorDeSaudeGrpc grpcHealthIndicator(ServidorGrpc servidor) {
        return new IndicadorDeSaudeGrpc(servidor);
    }

    @Bean
    FabricaDeCanais fabricaDeCanais(PropriedadesGrpc propriedades) {
        return new FabricaDeCanais(propriedades);
    }
}
