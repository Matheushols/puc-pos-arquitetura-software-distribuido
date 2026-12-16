package br.pucminas.bloco.aplicacao.servidor;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Hands the authenticated {@link Solicitante} to the controllers as a parameter, so the REST adapters do not need
 * to know Spring Security.
 */
@Configuration
class ConfiguracaoWeb implements WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvedores) {
        resolvedores.add(new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parametro) {
                return parametro.getParameterType() == Solicitante.class;
            }

            @Override
            public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo,
                                          NativeWebRequest pedido, WebDataBinderFactory fabrica) {
                Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
                if (autenticacao == null || !(autenticacao.getPrincipal() instanceof Solicitante solicitante)) {
                    throw new IllegalStateException("requisição sem solicitante autenticado");
                }
                return solicitante;
            }
        });
    }
}
