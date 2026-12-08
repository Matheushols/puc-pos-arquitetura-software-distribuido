package br.pucminas.volta.antifraude;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Antifraude: evaluates every registered purchase and keeps the queue of suspicious ones for the analysts. */
@SpringBootApplication
public class AntifraudeApplication {

    public static void main(String[] args) {
        SpringApplication.run(AntifraudeApplication.class, args);
    }
}
