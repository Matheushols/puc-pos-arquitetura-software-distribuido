package br.pucminas.rango.presentation;

import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.business.excecao.ForaDoRaioException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.model.StatusPedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ApiExceptionHandlerTest.ControllerDeTeste.class)
@Import(ApiExceptionHandlerTest.ControllerDeTeste.class)
class ApiExceptionHandlerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void foraDoRaioViraProblemDetail422() throws Exception {
        mvc.perform(get("/teste/fora-do-raio"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/erros/fora-do-raio-de-entrega"))
                .andExpect(jsonPath("$.title").value("Endereço fora do raio de entrega"))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").value("O restaurante Sushi Kaze entrega até 5,0 km e o endereço está a 6,6 km."))
                .andExpect(jsonPath("$.instance").value("/teste/fora-do-raio"));
    }

    @Test
    void cupomInvalidoDizQualCondicaoFalhou() throws Exception {
        mvc.perform(get("/teste/cupom"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Cupom inválido"))
                .andExpect(jsonPath("$.detail").value("O cupom X não pode ser usado: expirou."));
    }

    @Test
    void outraRegraDeNegocioUsaOTituloGenerico() throws Exception {
        mvc.perform(get("/teste/regra"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("/erros/regra-de-negocio"));
    }

    @Test
    void recursoNaoEncontradoVira404() throws Exception {
        mvc.perform(get("/teste/nao-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Pedido 9 não encontrado."));
    }

    @Test
    void transicaoInvalidaVira409() throws Exception {
        mvc.perform(get("/teste/transicao"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/erros/transicao-invalida"))
                .andExpect(jsonPath("$.title").value("Transição de status inválida"));
    }

    @Test
    void bloqueioOtimistaVira409() throws Exception {
        mvc.perform(get("/teste/concorrencia"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito de atualização, tente novamente"));
    }

    @Test
    void corpoInvalidoVira400ComOsCampos() throws Exception {
        mvc.perform(post("/teste/corpo").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"))
                .andExpect(jsonPath("$.detail").value(containsString("nome:")));
    }

    @Test
    void jsonMalFormadoVira400() throws Exception {
        mvc.perform(post("/teste/corpo").contentType(MediaType.APPLICATION_JSON).content("{nome"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Requisição inválida"));
    }

    @Test
    void parametroDeTipoErradoVira400() throws Exception {
        mvc.perform(get("/teste/numero/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O parâmetro id tem um valor inválido."));
    }

    @Test
    void erroInesperadoVira500SemDetalhesTecnicos() throws Exception {
        mvc.perform(get("/teste/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Erro interno"))
                .andExpect(content().string(not(containsString("segredo"))))
                .andExpect(content().string(not(containsString("NullPointer"))));
    }

    @RestController
    static class ControllerDeTeste {

        record Corpo(@NotBlank String nome) {
        }

        @GetMapping("/teste/fora-do-raio")
        void foraDoRaio() {
            throw new ForaDoRaioException("Sushi Kaze", new BigDecimal("5.00"), new BigDecimal("6.63"));
        }

        @GetMapping("/teste/cupom")
        void cupom() {
            throw new CupomInvalidoException("X", "expirou");
        }

        @GetMapping("/teste/regra")
        void regra() {
            throw new RegraNegocioException("qualquer");
        }

        @GetMapping("/teste/nao-encontrado")
        void naoEncontrado() {
            throw new RecursoNaoEncontradoException("Pedido", 9L);
        }

        @GetMapping("/teste/transicao")
        void transicao() {
            throw new TransicaoInvalidaException(42L, StatusPedido.EM_PREPARO, "cancelado");
        }

        @GetMapping("/teste/concorrencia")
        void concorrencia() {
            throw new ObjectOptimisticLockingFailureException("Cupom", 1L);
        }

        @PostMapping("/teste/corpo")
        void corpo(@Valid @RequestBody Corpo corpo) {
        }

        @GetMapping("/teste/numero/{id}")
        void numero(@PathVariable Long id) {
        }

        @GetMapping("/teste/inesperado")
        void inesperado() {
            throw new NullPointerException("segredo");
        }
    }
}
