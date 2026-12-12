package br.pucminas.trilha.plataforma;

import br.pucminas.trilha.plataforma.consumo.BackOffEmSequencia;
import br.pucminas.trilha.plataforma.consumo.EventoRejeitadoException;
import br.pucminas.trilha.plataforma.consumo.ReceptorDeEventos;
import br.pucminas.trilha.plataforma.consumo.RegistroDeProcessados;
import br.pucminas.trilha.plataforma.consumo.RegistroEmMemoria;
import br.pucminas.trilha.plataforma.erros.TratadorDeErrosComum;
import br.pucminas.trilha.plataforma.eventos.EventoIlegivelException;
import br.pucminas.trilha.plataforma.http.FornecedorDeToken;
import br.pucminas.trilha.plataforma.http.ServicoClienteProperties;
import br.pucminas.trilha.plataforma.http.TokenDeServico;
import br.pucminas.trilha.plataforma.outbox.EnvioDeEventos;
import br.pucminas.trilha.plataforma.rastreamento.FiltroDeCorrelacao;
import br.pucminas.trilha.plataforma.seguranca.SegurancaPadrao;
import br.pucminas.trilha.plataforma.seguranca.SegurancaProperties;
import br.pucminas.trilha.plataforma.seguranca.ValidacaoDoToken;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.nio.charset.StandardCharsets;
import java.time.Clock;

/** What every Java service gets by depending on the chassis (section 11.1). */
@AutoConfiguration(after = KafkaAutoConfiguration.class)
@EnableScheduling
@EnableConfigurationProperties({PlataformaProperties.class, SegurancaProperties.class, ServicoClienteProperties.class})
public class ConfiguracaoPlataforma {

    /** Header that tells which consumer gave up on an event sent to the DLQ. */
    public static final String CABECALHO_CONSUMIDOR = "trilha-consumidor";
    public static final String SUFIXO_DLQ = ".dlq";

    @Bean
    @ConditionalOnMissingBean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** Signature by the Keycloak keys (JWKS), then issuer, audience and expiry. The keys are read on first use. */
    @Bean
    @ConditionalOnMissingBean
    JwtDecoder decodificadorDeToken(SegurancaProperties seguranca) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withJwkSetUri(seguranca.jwkSetUri()).build();
        decodificador.setJwtValidator(ValidacaoDoToken.regras(seguranca.emissor(), seguranca.publico()));
        return decodificador;
    }

    @Bean
    SegurancaPadrao segurancaPadrao() {
        return new SegurancaPadrao();
    }

    @Bean
    TratadorDeErrosComum tratadorDeErrosComum() {
        return new TratadorDeErrosComum();
    }

    @Bean
    FilterRegistrationBean<FiltroDeCorrelacao> filtroDeCorrelacao() {
        FilterRegistrationBean<FiltroDeCorrelacao> registro = new FilterRegistrationBean<>(new FiltroDeCorrelacao());
        registro.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registro;
    }

    @Bean
    EnvioDeEventos envioDeEventos(KafkaTemplate<String, String> kafka) {
        return new EnvioDeEventos(kafka);
    }

    @Bean
    @ConditionalOnMissingBean
    RegistroDeProcessados registroEmMemoria() {
        return new RegistroEmMemoria();
    }

    @Bean
    ReceptorDeEventos receptorDeEventos(RegistroDeProcessados registro) {
        return new ReceptorDeEventos(registro);
    }

    /**
     * Temporary errors get the configured retries (1, 5 and 30 seconds), then the event goes to {@code <topic>.dlq}.
     * Unreadable events and broken rules go there at once. Either way the partition moves on.
     */
    @Bean
    @ConditionalOnMissingBean
    CommonErrorHandler tratadorDeErrosDosConsumidores(KafkaTemplate<String, String> kafka,
                                                      PlataformaProperties propriedades,
                                                      @Value("${spring.application.name}") String consumidor) {
        DeadLetterPublishingRecoverer paraDlq = new DeadLetterPublishingRecoverer(kafka,
                (registro, erro) -> new TopicPartition(registro.topic() + SUFIXO_DLQ, 0));
        paraDlq.setHeadersFunction((registro, erro) -> {
            RecordHeaders cabecalhos = new RecordHeaders();
            cabecalhos.add(CABECALHO_CONSUMIDOR, consumidor.getBytes(StandardCharsets.UTF_8));
            return cabecalhos;
        });
        DefaultErrorHandler tratador = new DefaultErrorHandler(paraDlq,
                new BackOffEmSequencia(propriedades.consumidor().tentativas()));
        tratador.addNotRetryableExceptions(EventoIlegivelException.class, EventoRejeitadoException.class);
        return tratador;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty("trilha.servico-cliente.token-uri")
    FornecedorDeToken tokenDeServico(ServicoClienteProperties credenciais, Clock relogio) {
        return new TokenDeServico(credenciais, relogio);
    }
}
