package br.pucminas.garagem.precos;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableConfigurationProperties(PropriedadesPrecos.class)
public class PrecosApplication {

    public static void main(String[] argumentos) {
        SpringApplication.run(PrecosApplication.class, argumentos);
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
