package br.pucminas.volta.compras;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Compras: receives the store webhooks, records the purchase and publishes the fact. It knows no other service:
 * whatever happens after a purchase is decided by whoever listens to the {@code compras} topic.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ComprasApplication {

    public static void main(String[] args) {
        SpringApplication.run(ComprasApplication.class, args);
    }
}
