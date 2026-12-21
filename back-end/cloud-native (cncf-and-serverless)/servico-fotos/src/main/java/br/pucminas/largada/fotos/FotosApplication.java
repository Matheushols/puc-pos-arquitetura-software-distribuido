package br.pucminas.largada.fotos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FotosApplication {

    public static void main(String[] args) {
        SpringApplication.run(FotosApplication.class, args);
    }
}
