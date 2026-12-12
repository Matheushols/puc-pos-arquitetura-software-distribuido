package br.pucminas.navalha.web;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.web.servlet.error.ErrorViewResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.ModelAndView;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;

import java.util.Map;

@Configuration
class ConfiguracaoWeb {

    /** Section 10.3: every {@code redirect:} after a POST answers 303 See Other, so the browser follows with a GET. */
    @Bean
    static BeanPostProcessor redirecionamentoSeeOther() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String nome) {
                if (bean instanceof ThymeleafViewResolver resolvedor) {
                    resolvedor.setRedirectHttp10Compatible(false);
                }
                return bean;
            }
        };
    }

    /** Errors that never reach a controller (unknown URL, 403 from the security filter) also get Navalha's pages. */
    @Bean
    ErrorViewResolver paginasDeErro() {
        return (requisicao, status, modelo) -> new ModelAndView(pagina(status), Map.of(), status);
    }

    static String pagina(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "erro/404";
            case FORBIDDEN -> "erro/403";
            default -> status.is4xxClientError() ? "erro/400" : "erro/500";
        };
    }
}
