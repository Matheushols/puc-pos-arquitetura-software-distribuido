package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.contas.GerarPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The REST adapter alone: Spring MVC, the controller and its presenters, with the use cases on in-memory
 * repositories. The caller comes from a test header instead of a real token.
 */
@WebMvcTest(controllers = RateioController.class)
class RateioControllerTest {

    @SpringBootConfiguration
    @Import({RateioController.class, TratadorDeErrosRest.class})
    static class Configuracao implements WebMvcConfigurer {

        private final Cenario cenario = new Cenario();

        @Bean
        FecharMesERatear fecharMesERatear() {
            return cenario.fecharMesERatear();
        }

        @Bean
        GerarPrestacaoDeContas gerarPrestacaoDeContas() {
            return cenario.gerarPrestacaoDeContas();
        }

        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvedores) {
            resolvedores.add(new HandlerMethodArgumentResolver() {
                @Override
                public boolean supportsParameter(MethodParameter parametro) {
                    return parametro.getParameterType() == Solicitante.class;
                }

                @Override
                public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo,
                                              NativeWebRequest pedido, WebDataBinderFactory binder) {
                    String unidade = pedido.getHeader("X-Morador");
                    return unidade == null ? Cenario.SINDICO : Cenario.morador(unidade);
                }
            });
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void fechamentoEmJsonComOsValoresDaSecao15() throws Exception {
        mvc.perform(post("/api/v1/condominios/ipe/competencias/2026-12/fechamento"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.competencia").value("2026-12"))
                .andExpect(jsonPath("$.status").value("FECHADA"))
                .andExpect(jsonPath("$.totalRateado").value(20460.00))
                .andExpect(jsonPath("$.sobraParaFundo").value(0.12))
                .andExpect(jsonPath("$.cotas.length()").value(24))
                .andExpect(jsonPath("$.cotas[?(@.unidade == '101')].valor").value(730.72))
                .andExpect(jsonPath("$.cotas[?(@.unidade == '1201')].fracao").value("2/28"));

        mvc.perform(post("/api/v1/condominios/ipe/competencias/2026-12/fechamento"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("competencia-ja-fechada"))
                .andExpect(jsonPath("$.detail").value("Competência 12/2026 já está fechada"));
    }

    @Test
    void condominoRecebe403() throws Exception {
        mvc.perform(post("/api/v1/condominios/ipe/competencias/2026-12/fechamento").header("X-Morador", "302"))
                .andExpect(status().isForbidden());
    }

    @Test
    void competenciaMalEscritaEh400SemChegarAoCasoDeUso() throws Exception {
        mvc.perform(post("/api/v1/condominios/ipe/competencias/dezembro/fechamento"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("entrada-invalida"));
    }

    @Test
    void prestacaoDeContasDeCompetenciaAberta() throws Exception {
        mvc.perform(get("/api/v1/condominios/ipe/competencias/2027-01/prestacao-de-contas"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("competencia-nao-fechada"));
    }
}
