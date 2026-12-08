package br.pucminas.volta.carteira;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Carteira: users, the immutable statement, the balance and PIX withdrawals. The only owner of personal data. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CarteiraApplication {

    public static void main(String[] args) {
        SpringApplication.run(CarteiraApplication.class, args);
    }
}
