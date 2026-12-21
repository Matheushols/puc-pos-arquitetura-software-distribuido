package br.pucminas.largada.processador;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = {"br.pucminas.largada.processador", "br.pucminas.largada.cronometragem"})
public class ProcessadorApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProcessadorApplication.class, args);
    }
}
