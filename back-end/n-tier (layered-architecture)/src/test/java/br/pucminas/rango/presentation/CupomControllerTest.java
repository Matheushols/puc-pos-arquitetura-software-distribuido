package br.pucminas.rango.presentation;

import br.pucminas.rango.business.CupomService;
import br.pucminas.rango.business.comando.NovoCupom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CupomController.class)
class CupomControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CupomService cupons;

    @Test
    void cadastraCupom() throws Exception {
        when(cupons.cadastrar(any(NovoCupom.class))).thenReturn(bemVindo10());

        mvc.perform(post("/api/v1/cupons").contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"BEMVINDO10","tipo":"PERCENTUAL","valor":10,"valorMaximoDesconto":15.00,
                         "pedidoMinimo":30.00,"validoAte":"2099-12-31T23:59:59Z","limiteUsos":1000}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/cupons/BEMVINDO10"))
                .andExpect(jsonPath("$.validoAte").value("2027-12-31T23:59:59Z"))
                .andExpect(jsonPath("$.usosRealizados").value(0));
    }

    @Test
    void validadeNoPassadoVira400() throws Exception {
        mvc.perform(post("/api/v1/cupons").contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"VELHO","tipo":"VALOR_FIXO","valor":5,"validoAte":"2020-01-01T00:00:00Z","limiteUsos":1}"""))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cupons);
    }

    @Test
    void tipoDesconhecidoVira400() throws Exception {
        mvc.perform(post("/api/v1/cupons").contentType(MediaType.APPLICATION_JSON).content("""
                        {"codigo":"X1X","tipo":"LEVE3PAGUE2","validoAte":"2099-01-01T00:00:00Z","limiteUsos":1}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultaCupomPorCodigo() throws Exception {
        when(cupons.buscarPorCodigo("bemvindo10")).thenReturn(bemVindo10());

        mvc.perform(get("/api/v1/cupons/bemvindo10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("BEMVINDO10"))
                .andExpect(jsonPath("$.tipo").value("PERCENTUAL"));
    }
}
