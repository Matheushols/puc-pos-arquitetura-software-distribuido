package br.pucminas.volta.entrada;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** The entry API (section 7): the only open door, in front of the six services. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class EntradaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EntradaApplication.class, args);
    }
}
