package br.pucminas.plateia.unidade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** One processing unit: the sale logic plus a slice of the in-memory data grid (section 7.1). */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class PlateiaUnidadeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlateiaUnidadeApplication.class, args);
    }
}
