package br.pucminas.bloco.aplicacao.config;

import br.pucminas.bloco.adaptadores.entrada.rest.VerificadorDeAssinatura;
import br.pucminas.bloco.adaptadores.saida.boleto.GeradorBoletosHttp;
import br.pucminas.bloco.adaptadores.saida.email.NotificadorEmail;
import br.pucminas.bloco.casosdeuso.portas.GeradorBoletos;
import br.pucminas.bloco.casosdeuso.portas.Notificador;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.OffsetDateTime;

/**
 * The adapters that need configuration. Swapping the bank that issues the boletos means changing the
 * {@link GeradorBoletos} bean here, and nothing in the inner circles (section 10.1).
 */
@Configuration
@EnableConfigurationProperties(PropriedadesDoBloco.class)
class AdaptadoresConfig {

    @Bean
    Relogio relogio(PropriedadesDoBloco propriedades) {
        String inicio = propriedades.relogioInicio();
        return new RelogioSistema(propriedades.fuso(),
                inicio == null || inicio.isBlank() ? null : OffsetDateTime.parse(inicio).toInstant());
    }

    @Bean
    GeradorBoletos geradorBoletos(PropriedadesDoBloco propriedades) {
        return new GeradorBoletosHttp(propriedades.boletoUrl());
    }

    @Bean
    Notificador notificador(JavaMailSender correio, JdbcClient jdbc, PropriedadesDoBloco propriedades) {
        return new NotificadorEmail(correio, jdbc, propriedades.emailRemetente());
    }

    @Bean
    VerificadorDeAssinatura verificadorDeAssinatura(PropriedadesDoBloco propriedades) {
        return new VerificadorDeAssinatura(propriedades.webhookSecret());
    }
}
