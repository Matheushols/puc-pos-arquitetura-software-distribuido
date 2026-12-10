package br.pucminas.plateia.gravador;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** The data writer: the only process that writes to the database (section 9.5). It does not know the grid. */
@SpringBootApplication
public class PlateiaGravadorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlateiaGravadorApplication.class, args);
    }
}
