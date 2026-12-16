package br.pucminas.hospeda.api.filtros;

import br.pucminas.hospeda.dominio.Parceiro;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/** Controllers receive the consumer identified by {@link FiltroEscopoParceiro} as a {@link Parceiro} argument. */
@Configuration
class ConfiguracaoWeb implements WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvedores) {
        resolvedores.add(new ConsumidorDaRequisicao());
    }

    private static final class ConsumidorDaRequisicao implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parametro) {
            return Parceiro.class.equals(parametro.getParameterType());
        }

        @Override
        public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer mav,
                                      NativeWebRequest requisicao, WebDataBinderFactory binder) {
            Object consumidor = requisicao.getAttribute(FiltroEscopoParceiro.ATRIBUTO,
                    RequestAttributes.SCOPE_REQUEST);
            if (consumidor == null) {
                throw new IllegalStateException("Rota sem consumidor identificado pelo filtro de escopo");
            }
            return consumidor;
        }
    }
}
