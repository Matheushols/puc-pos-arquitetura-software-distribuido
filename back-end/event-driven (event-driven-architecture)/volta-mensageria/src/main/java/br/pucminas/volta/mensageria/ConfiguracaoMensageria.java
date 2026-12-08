package br.pucminas.volta.mensageria;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/** Everything a service needs to publish and receive events by direct HTTP calls, without Kafka or Redis. */
@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(MensageriaProperties.class)
@ComponentScan(basePackages = {
        "br.pucminas.volta.mensageria.publicacao",
        "br.pucminas.volta.mensageria.entrega",
        "br.pucminas.volta.mensageria.consumo"})
public class ConfiguracaoMensageria {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock relogio() {
        return Clock.systemUTC();
    }
}
