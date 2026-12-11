package br.pucminas.aval.entrada;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** The entry API: the only open door. Behind it, the business service, the analyst panel and the simulator. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class EntradaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EntradaApplication.class, args);
    }
}
