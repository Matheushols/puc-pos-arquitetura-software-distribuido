package br.pucminas.garagem.plataforma;

import javax.sql.DataSource;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.graphql.GraphQlAutoConfiguration;
import org.springframework.boot.autoconfigure.graphql.GraphQlSourceBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.graphql.data.federation.FederationSchemaFactory;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;

import br.pucminas.garagem.plataforma.erros.ResolvedorDeErros;
import br.pucminas.garagem.plataforma.escalares.Escalares;
import br.pucminas.garagem.plataforma.federacao.EsquemaFederado;
import br.pucminas.garagem.plataforma.identidade.InterceptorDeIdentidade;
import br.pucminas.garagem.plataforma.sql.FonteDeDadosContada;
import br.pucminas.garagem.plataforma.sql.InterceptorDeContagem;

/** What every subgraph needs. It holds no business rule: subgraphs share only the schema and the events. */
@AutoConfiguration(before = GraphQlAutoConfiguration.class)
public class ConfiguracaoDaPlataforma {

    @Bean
    FederationSchemaFactory fabricaDeEsquemaFederado() {
        return new FederationSchemaFactory();
    }

    @Bean
    GraphQlSourceBuilderCustomizer esquemaFederado(FederationSchemaFactory fabrica) {
        return construtor -> construtor.schemaFactory(new EsquemaFederado(fabrica)::criar);
    }

    @Bean
    RuntimeWiringConfigurer escalares() {
        return ligacoes -> ligacoes.scalar(Escalares.DINHEIRO).scalar(Escalares.DATE_TIME);
    }

    @Bean
    ResolvedorDeErros resolvedorDeErros() {
        return new ResolvedorDeErros();
    }

    @Bean
    InterceptorDeIdentidade interceptorDeIdentidade() {
        return new InterceptorDeIdentidade();
    }

    @Bean
    InterceptorDeContagem interceptorDeContagem(Environment ambiente) {
        return new InterceptorDeContagem(
                ambiente.getProperty("garagem.contagem-na-resposta", Boolean.class, false));
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.jdbc.core.simple.JdbcClient")
    static class Contagem {

        @Bean
        static BeanPostProcessor contaConsultasSql() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String nome) {
                    return bean instanceof DataSource fonte ? FonteDeDadosContada.envolver(fonte) : bean;
                }
            };
        }
    }
}
