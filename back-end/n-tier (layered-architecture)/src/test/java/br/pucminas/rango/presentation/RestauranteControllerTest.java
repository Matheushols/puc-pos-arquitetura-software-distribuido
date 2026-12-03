package br.pucminas.rango.presentation;

import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.business.RestauranteProximo;
import br.pucminas.rango.business.RestauranteService;
import br.pucminas.rango.business.SecaoCardapio;
import br.pucminas.rango.business.comando.NovoRestaurante;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.model.Restaurante;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static br.pucminas.rango.DadosDeTeste.batataRustica;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RestauranteController.class)
class RestauranteControllerTest {

    private static final String RESTAURANTE_VALIDO = """
            {"nome":"Brasa Burger","cnpj":"11222333000181","categoria":"LANCHES",
             "latitude":-19.9385,"longitude":-43.9343,"raioEntregaKm":7.0,"pedidoMinimo":25.00,
             "taxaBase":5.00,"valorPorKm":1.20,"abertura":"18:00","fechamento":"02:00"}""";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PedidoService pedidos;
    @MockitoBean
    private RestauranteService restaurantes;

    @Test
    void cadastraRestauranteERespondeComLocation() throws Exception {
        Restaurante brasa = comId(brasaBurger(), 1L);
        when(restaurantes.cadastrar(any(NovoRestaurante.class))).thenReturn(brasa);
        when(restaurantes.estaAberto(brasa)).thenReturn(true);

        mvc.perform(post("/api/v1/restaurantes").contentType(MediaType.APPLICATION_JSON).content(RESTAURANTE_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/restaurantes/1"))
                .andExpect(jsonPath("$.nome").value("Brasa Burger"))
                .andExpect(jsonPath("$.abertura").value("18:00"))
                .andExpect(jsonPath("$.aberto").value(true));
    }

    @Test
    void cnpjMalFormadoVira400SemChamarONegocio() throws Exception {
        mvc.perform(post("/api/v1/restaurantes").contentType(MediaType.APPLICATION_JSON)
                        .content(RESTAURANTE_VALIDO.replace("11222333000181", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("cnpj: deve ter 14 dígitos"));
        verifyNoInteractions(restaurantes);
    }

    @Test
    void cnpjRepetidoVira409() throws Exception {
        when(restaurantes.cadastrar(any())).thenThrow(new RecursoDuplicadoException("Já existe."));

        mvc.perform(post("/api/v1/restaurantes").contentType(MediaType.APPLICATION_JSON).content(RESTAURANTE_VALIDO))
                .andExpect(status().isConflict());
    }

    @Test
    void listaRestaurantesQueEntregamNoFormatoDaEspecificacao() throws Exception {
        Restaurante brasa = comId(brasaBurger(), 1L);
        RestauranteProximo proximo = new RestauranteProximo(brasa, 6.3295, dinheiro("10.20"), true);
        when(restaurantes.buscarQueEntregamEm(eq(1L), eq(null), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(proximo), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/restaurantes").param("enderecoId", "1").param("apenasAbertos", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].distanciaKm").value(6.33))
                .andExpect(jsonPath("$.content[0].taxaEntrega").value(10.20))
                .andExpect(jsonPath("$.content[0].aberto").value(true))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void buscaSemEnderecoVira400() throws Exception {
        mvc.perform(get("/api/v1/restaurantes")).andExpect(status().isBadRequest());
    }

    @Test
    void restauranteInexistenteVira404() throws Exception {
        when(restaurantes.buscar(9L)).thenThrow(new RecursoNaoEncontradoException("Restaurante", 9L));

        mvc.perform(get("/api/v1/restaurantes/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Restaurante 9 não encontrado."));
    }

    @Test
    void pausaERetomaSemConteudo() throws Exception {
        mvc.perform(post("/api/v1/restaurantes/1/pausa")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/restaurantes/1/pausa")).andExpect(status().isNoContent());

        verify(restaurantes).pausar(1L);
        verify(restaurantes).retomar(1L);
    }

    @Test
    void marcaItemComoEsgotado() throws Exception {
        mvc.perform(put("/api/v1/restaurantes/1/itens/4/disponibilidade").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"disponivel\": false}"))
                .andExpect(status().isNoContent());

        verify(restaurantes).alterarDisponibilidade(1L, 4L, false);
    }

    @Test
    void cardapioVemAgrupadoPorCategoria() throws Exception {
        Restaurante brasa = comId(brasaBurger(), 1L);
        when(restaurantes.cardapio(1L)).thenReturn(List.of(
                new SecaoCardapio("Acompanhamentos", List.of(comId(batataRustica(brasa), 3L)))));

        mvc.perform(get("/api/v1/restaurantes/1/cardapio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secoes[0].categoria").value("Acompanhamentos"))
                .andExpect(jsonPath("$.secoes[0].itens[0].nome").value("Batata Rústica"))
                .andExpect(jsonPath("$.secoes[0].itens[0].preco").value(16.50));
    }
}
