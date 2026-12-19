package br.pucminas.garagem.vendedores;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import br.pucminas.garagem.plataforma.cifra.Cifrador;

@SpringBootApplication
@EnableConfigurationProperties(PropriedadesVendedores.class)
public class VendedoresApplication {

    public static void main(String[] argumentos) {
        SpringApplication.run(VendedoresApplication.class, argumentos);
    }

    @Bean
    Cifrador cifradorDeTelefones(PropriedadesVendedores propriedades) {
        return new Cifrador(propriedades.chaveCifraTelefone());
    }
}
