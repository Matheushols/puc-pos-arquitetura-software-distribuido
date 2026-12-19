package br.pucminas.garagem.anuncios;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import br.pucminas.garagem.plataforma.cifra.Cifrador;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(PropriedadesAnuncios.class)
public class AnunciosApplication {

    public static void main(String[] argumentos) {
        SpringApplication.run(AnunciosApplication.class, argumentos);
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    Cifrador cifradorDePlacas(PropriedadesAnuncios propriedades) {
        return new Cifrador(propriedades.chaveCifraPlaca());
    }
}
