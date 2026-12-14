package br.pucminas.chave.financeiro.aplicacao;

import br.pucminas.chave.financeiro.dominio.CalculadoraAcertoCaucao;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoDoFinanceiro {

    @Bean
    CalculadoraAcertoCaucao calculadoraAcertoCaucao() {
        return new CalculadoraAcertoCaucao();
    }
}
