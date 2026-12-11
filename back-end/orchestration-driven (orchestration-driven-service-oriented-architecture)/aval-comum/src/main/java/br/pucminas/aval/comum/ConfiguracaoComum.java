package br.pucminas.aval.comum;

import br.pucminas.aval.comum.erros.TratadorDeErrosComum;
import br.pucminas.aval.comum.seguranca.ChaveDeServicoFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.util.Locale;

/**
 * Picked up by every service that has this module: error format, the guard of the internal routes and the language
 * of the messages.
 */
@AutoConfiguration(before = WebMvcAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(TratadorDeErrosComum.class)
public class ConfiguracaoComum {

    @Bean
    FilterRegistrationBean<ChaveDeServicoFilter> chaveDeServico(@Value("${aval.servico.chave}") String chave) {
        var registro = new FilterRegistrationBean<>(new ChaveDeServicoFilter(chave));
        registro.addUrlPatterns("/interno/*");
        return registro;
    }

    /** Validation messages in Portuguese whatever the JVM default or the Accept-Language of the caller. */
    @Bean
    LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.of("pt", "BR"));
    }
}
