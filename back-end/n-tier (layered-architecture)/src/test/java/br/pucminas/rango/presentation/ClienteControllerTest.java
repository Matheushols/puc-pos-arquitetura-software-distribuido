package br.pucminas.rango.presentation;

import br.pucminas.rango.business.ClienteService;
import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.business.comando.NovoCliente;
import br.pucminas.rango.business.comando.NovoEndereco;
import br.pucminas.rango.model.Cliente;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.puc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClienteController.class)
class ClienteControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PedidoService pedidos;
    @MockitoBean
    private ClienteService clientes;

    @Test
    void cadastraCliente() throws Exception {
        when(clientes.cadastrar(any(NovoCliente.class))).thenReturn(comId(ana(), 1L));

        mvc.perform(post("/api/v1/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana Souza\",\"email\":\"ana@exemplo.com\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/clientes/1"))
                .andExpect(jsonPath("$.email").value("ana@exemplo.com"));
    }

    @Test
    void emailInvalidoVira400() throws Exception {
        mvc.perform(post("/api/v1/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana\",\"email\":\"ana\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(clientes);
    }

    @Test
    void cadastraEnderecoComCoordenadas() throws Exception {
        Cliente ana = comId(ana(), 1L);
        when(clientes.cadastrarEndereco(eq(1L), any(NovoEndereco.class))).thenReturn(comId(puc(ana), 1L));

        mvc.perform(post("/api/v1/clientes/1/enderecos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"apelido":"PUC","logradouro":"Av. Dom José Gaspar","numero":"500",
                         "bairro":"Coração Eucarístico","cidade":"Belo Horizonte","cep":"30535901",
                         "latitude":-19.9228,"longitude":-43.9925}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.latitude").value(-19.9228));
    }

    @Test
    void latitudeForaDoIntervaloVira400() throws Exception {
        mvc.perform(post("/api/v1/clientes/1/enderecos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"apelido":"X","logradouro":"Rua","numero":"1","bairro":"B","cidade":"C","cep":"30535901",
                         "latitude":-91,"longitude":0}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("latitude:")));
    }

    @Test
    void listaEnderecos() throws Exception {
        when(clientes.listarEnderecos(1L)).thenReturn(List.of(comId(puc(comId(ana(), 1L)), 1L)));

        mvc.perform(get("/api/v1/clientes/1/enderecos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].apelido").value("PUC"));
    }
}
