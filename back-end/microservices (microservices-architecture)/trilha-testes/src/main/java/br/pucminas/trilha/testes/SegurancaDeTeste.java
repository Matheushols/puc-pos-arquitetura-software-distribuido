package br.pucminas.trilha.testes;

import br.pucminas.trilha.plataforma.http.FornecedorDeToken;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/** Import in a service test: tokens from {@link TokensDeTeste} are accepted, and internal calls carry one. */
@TestConfiguration(proxyBeanMethods = false)
public class SegurancaDeTeste {

    @Bean
    JwtDecoder decodificadorDeTeste() {
        return TokensDeTeste.decodificador();
    }

    @Bean
    FornecedorDeToken tokenDeServicoDeTeste() {
        return TokensDeTeste::servico;
    }
}
