package br.pucminas.aval.comum;

import br.pucminas.aval.comum.erros.TratadorDeErrosComum;
import br.pucminas.aval.comum.seguranca.ChaveDeServicoFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** Picked up by every service that has this module: error format and the guard of the internal routes. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(TratadorDeErrosComum.class)
public class ConfiguracaoComum {

    @Bean
    FilterRegistrationBean<ChaveDeServicoFilter> chaveDeServico(@Value("${aval.servico.chave}") String chave) {
        var registro = new FilterRegistrationBean<>(new ChaveDeServicoFilter(chave));
        registro.addUrlPatterns("/interno/*");
        return registro;
    }
}
