package br.pucminas.pulso.aulas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Aulas service: class types, schedule, reservations, waiting list and no-shows. Owns the aulas schema. */
@SpringBootApplication
public class AulasApplication {

    public static void main(String[] args) {
        SpringApplication.run(AulasApplication.class, args);
    }
}
