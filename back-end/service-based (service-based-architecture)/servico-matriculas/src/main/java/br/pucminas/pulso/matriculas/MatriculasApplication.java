package br.pucminas.pulso.matriculas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Matriculas service: students, units, plans, enrollments and freezes. Owns the comum and matriculas schemas. */
@SpringBootApplication
public class MatriculasApplication {

    public static void main(String[] args) {
        SpringApplication.run(MatriculasApplication.class, args);
    }
}
