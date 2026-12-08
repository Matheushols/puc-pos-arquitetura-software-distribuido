package br.pucminas.pulso.acesso;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Acesso service: turnstiles, entry decisions, passes and the offline list. Owns the acesso schema. */
@SpringBootApplication
public class AcessoApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcessoApplication.class, args);
    }
}
