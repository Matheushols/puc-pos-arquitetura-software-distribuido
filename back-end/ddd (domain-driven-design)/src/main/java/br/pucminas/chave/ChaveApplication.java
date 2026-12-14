package br.pucminas.chave;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Section 11.1: one application, one module per bounded context. Every direct sub-package is a module, and
 * {@code ApplicationModules.verify()} checks that they only talk through events and public types.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@Modulithic(systemName = "Chave", sharedModules = {"comum", "linguagem", "plataforma"})
public class ChaveApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChaveApplication.class, args);
    }
}
