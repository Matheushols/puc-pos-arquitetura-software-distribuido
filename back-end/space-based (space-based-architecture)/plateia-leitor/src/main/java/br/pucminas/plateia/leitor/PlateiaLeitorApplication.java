package br.pucminas.plateia.leitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** The data reader runs once: waits for the writer, loads the grid, marks it ready and ends (section 19.2). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PlateiaLeitorApplication {

    public static void main(String[] args) {
        System.exit(SpringApplication.exit(SpringApplication.run(PlateiaLeitorApplication.class, args)));
    }
}
