package br.pucminas.bloco.aplicacao;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Server mode: the API and the scheduler. Section 8.5: this module is the main component, the dirtiest place of
 * the system, which knows every detail so that nothing else has to.
 */
@SpringBootApplication(scanBasePackages = {
        "br.pucminas.bloco.aplicacao.config",
        "br.pucminas.bloco.aplicacao.servidor",
        "br.pucminas.bloco.adaptadores"})
@EnableScheduling
public class BlocoApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlocoApplication.class, args);
    }
}
