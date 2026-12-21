package br.pucminas.largada.plataforma;

import br.pucminas.largada.plataforma.dados.ProtecaoDeDados;
import br.pucminas.largada.plataforma.erros.TratadorDeProblemas;
import br.pucminas.largada.plataforma.eventos.Broker;
import br.pucminas.largada.plataforma.eventos.Eventos;
import br.pucminas.largada.plataforma.eventos.Rastro;
import br.pucminas.largada.plataforma.objetos.Armazenamento;
import br.pucminas.largada.plataforma.seguranca.ChavesDeCanal;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.nats.client.Connection;
import io.nats.client.Nats;
import io.nats.client.Options;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

/** What every service of Largada gets by adding this dependency (section 6.5). */
@AutoConfiguration
@EnableConfigurationProperties(PlataformaProperties.class)
public class PlataformaAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnWebApplication
    TratadorDeProblemas tratadorDeProblemas() {
        return new TratadorDeProblemas();
    }

    @Bean
    Rastro rastro(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagador) {
        return new Rastro(tracer.getIfAvailable(), propagador.getIfAvailable());
    }

    @Bean
    @ConditionalOnProperty("largada.cifra-segredo")
    ProtecaoDeDados protecaoDeDados(PlataformaProperties propriedades) {
        return new ProtecaoDeDados(propriedades.cifraSegredo(), propriedades.cpfHashSegredo());
    }

    @Bean
    @ConditionalOnProperty("largada.broker-url")
    Broker broker(PlataformaProperties propriedades, ObjectMapper json, Rastro rastro) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        return new Broker(http, propriedades.brokerUrl(), json, rastro);
    }

    /** The channels are keys of the organizer, the timer and the photographer. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication
    static class Canais implements WebMvcConfigurer {

        private final PlataformaProperties propriedades;

        Canais(PlataformaProperties propriedades) {
            this.propriedades = propriedades;
        }

        @Override
        public void addInterceptors(InterceptorRegistry registro) {
            registro.addInterceptor(new ChavesDeCanal(propriedades.chaves()));
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Nats.class)
    @ConditionalOnProperty("largada.nats-url")
    static class Mensageria {

        @Bean(destroyMethod = "close")
        Connection conexaoNats(PlataformaProperties propriedades) throws IOException, InterruptedException {
            Options opcoes = new Options.Builder()
                    .server(propriedades.natsUrl())
                    .connectionName(propriedades.nomeDoServico())
                    .maxReconnects(-1)
                    .reconnectWait(Duration.ofSeconds(1))
                    .build();
            return Nats.connect(opcoes);
        }

        @Bean
        Eventos eventos(Connection conexao, ObjectMapper json, Rastro rastro) throws IOException {
            return new Eventos(conexao, json, rastro);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "software.amazon.awssdk.services.s3.S3Client")
    @ConditionalOnProperty("largada.s3.url")
    static class Objetos {

        @Bean(destroyMethod = "close")
        Armazenamento armazenamento(PlataformaProperties propriedades) {
            return Armazenamento.criar(propriedades.s3());
        }
    }
}
