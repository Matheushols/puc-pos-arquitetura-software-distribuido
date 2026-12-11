package br.pucminas.aval.solicitacoes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SolicitacoesApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolicitacoesApplication.class, args);
    }
}
