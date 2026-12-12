package br.pucminas.trilha.aprendizado;

import br.pucminas.trilha.aprendizado.acesso.AcessoProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AcessoProperties.class)
public class AprendizadoApplication {

    public static void main(String[] args) {
        SpringApplication.run(AprendizadoApplication.class, args);
    }
}
