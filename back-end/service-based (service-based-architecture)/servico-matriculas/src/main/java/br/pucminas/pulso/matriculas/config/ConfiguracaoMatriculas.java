package br.pucminas.pulso.matriculas.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ConfiguracaoMatriculas {

    @Bean
    @ConditionalOnMissingBean
    Clock relogioDoSistema(@Value("${pulso.fuso-horario}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }

    /** Section 19: internal calls give up after 2 s; the retry job tries again later. */
    @Bean
    RestClient financeiro(RestClient.Builder construtor, @Value("${pulso.financeiro.url}") String url,
                          @Value("${pulso.financeiro.tempo-limite-ms}") int tempoLimiteMs) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(tempoLimiteMs);
        fabrica.setReadTimeout(tempoLimiteMs);
        return construtor.baseUrl(url).requestFactory(fabrica).build();
    }

    /** Tests turn the jobs off and call them directly, with a controlled clock. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pulso.agendamento.habilitado", havingValue = "true")
    static class Agendamento {
    }
}
