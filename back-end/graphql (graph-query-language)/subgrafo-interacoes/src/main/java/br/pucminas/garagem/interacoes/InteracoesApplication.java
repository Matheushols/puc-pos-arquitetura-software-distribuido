package br.pucminas.garagem.interacoes;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class InteracoesApplication {

    public static void main(String[] argumentos) {
        SpringApplication.run(InteracoesApplication.class, argumentos);
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
