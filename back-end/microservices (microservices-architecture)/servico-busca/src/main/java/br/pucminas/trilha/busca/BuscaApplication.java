package br.pucminas.trilha.busca;

import br.pucminas.trilha.busca.destaques.CatalogoProperties;
import br.pucminas.trilha.busca.indice.OpenSearchProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({OpenSearchProperties.class, CatalogoProperties.class})
public class BuscaApplication {

    public static void main(String[] args) {
        SpringApplication.run(BuscaApplication.class, args);
    }
}
