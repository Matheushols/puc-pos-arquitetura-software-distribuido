package br.pucminas.balcao.lojas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LojasApplication {

    public static void main(String[] args) {
        SpringApplication.run(LojasApplication.class, args);
    }
}
