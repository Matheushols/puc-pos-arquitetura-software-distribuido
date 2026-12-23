package br.coop.sol.assistente;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Section 13: answers with sources and reviews ADRs. It only reads documents: no action, no internet. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AssistenteApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssistenteApplication.class, args);
    }
}
