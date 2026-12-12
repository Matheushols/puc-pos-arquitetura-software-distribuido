package br.pucminas.navalha;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class NavalhaApplication {

    public static void main(String[] args) {
        SpringApplication.run(NavalhaApplication.class, args);
    }
}
