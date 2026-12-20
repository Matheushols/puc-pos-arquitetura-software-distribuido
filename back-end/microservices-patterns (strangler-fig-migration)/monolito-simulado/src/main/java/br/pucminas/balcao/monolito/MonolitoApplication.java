package br.pucminas.balcao.monolito;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** The simulated legacy (section 16): old tables, the till, the old app endpoints and the customer login. */
@SpringBootApplication
public class MonolitoApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonolitoApplication.class, args);
    }
}
