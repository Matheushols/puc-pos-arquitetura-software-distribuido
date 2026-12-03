package br.pucminas.rango.business;

import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.business.regras.HorarioFuncionamento;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido;
import br.pucminas.rango.business.regras.PoliticaAvaliacao;
import br.pucminas.rango.business.regras.PoliticaCupom;
import br.pucminas.rango.business.regras.ValidadorPedido;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/** Wires the plain-Java rules as beans, so the rule classes themselves stay free of Spring. */
@Configuration
@EnableConfigurationProperties(RangoProperties.class)
public class ConfiguracaoNegocio {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    HorarioFuncionamento horarioFuncionamento(RangoProperties propriedades) {
        return new HorarioFuncionamento(propriedades.fusoHorario());
    }

    @Bean
    CalculadoraEntrega calculadoraEntrega(RangoProperties propriedades) {
        return new CalculadoraEntrega(propriedades.pedido().distanciaIsentaKm());
    }

    @Bean
    PoliticaCupom politicaCupom() {
        return new PoliticaCupom();
    }

    @Bean
    MaquinaEstadosPedido maquinaEstadosPedido() {
        return new MaquinaEstadosPedido();
    }

    @Bean
    ValidadorPedido validadorPedido() {
        return new ValidadorPedido();
    }

    @Bean
    PoliticaAvaliacao politicaAvaliacao(RangoProperties propriedades) {
        return new PoliticaAvaliacao(Duration.ofDays(propriedades.pedido().diasParaAvaliar()));
    }
}
