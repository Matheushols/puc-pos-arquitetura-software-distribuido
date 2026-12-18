package br.pucminas.rotaviva.painel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Test panel for the browser: a REST facade with Swagger UI that forwards each call to the gRPC
 * services through the edge, presenting the painel-central certificate. Not part of the specification.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PainelSwaggerApplication {

    public static void main(String[] args) {
        SpringApplication.run(PainelSwaggerApplication.class, args);
    }
}
