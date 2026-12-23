package br.coop.sol;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ADR-SOL-01: a modular monolith. Every direct sub-package is a module, and the build checks that modules only talk
 * through their public types and events.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@Modulithic(systemName = "Sol", sharedModules = "plataforma")
public class SolApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolApplication.class, args);
    }
}
