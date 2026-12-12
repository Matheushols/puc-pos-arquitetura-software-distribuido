package br.pucminas.trilha.assinaturas;

import br.pucminas.trilha.assinaturas.pagamento.PagamentoProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(PagamentoProperties.class)
public class AssinaturasApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssinaturasApplication.class, args);
    }
}
