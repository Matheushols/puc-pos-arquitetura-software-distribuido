package br.pucminas.pulso.entrada;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Entry API (section 8.1): the only public door, in front of the four domain services. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class EntradaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EntradaApplication.class, args);
    }
}
