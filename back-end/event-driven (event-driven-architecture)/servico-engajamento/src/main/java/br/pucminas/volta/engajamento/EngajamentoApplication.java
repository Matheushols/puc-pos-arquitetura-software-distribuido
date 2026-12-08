package br.pucminas.volta.engajamento;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Engajamento: levels, referral bonus and the monthly ranking. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class EngajamentoApplication {

    public static void main(String[] args) {
        SpringApplication.run(EngajamentoApplication.class, args);
    }
}
