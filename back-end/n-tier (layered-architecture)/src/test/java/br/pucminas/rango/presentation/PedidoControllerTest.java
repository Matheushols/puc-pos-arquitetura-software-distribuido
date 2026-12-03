package br.pucminas.rango.presentation;

import br.pucminas.rango.business.AvaliacaoService;
import br.pucminas.rango.business.CotacaoPedido;
import br.pucminas.rango.business.PedidoService;
import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.RestauranteFechadoException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.business.regras.AcaoPedido;
import br.pucminas.rango.business.regras.Cotacao;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Avaliacao;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.PagamentoPedido;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.model.ValoresPedido;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PedidoController.class)
class PedidoControllerTest {

    private static final String PEDIDO = """
            {"clienteId":1,"restauranteId":1,"enderecoId":1,
             "itens":[{"itemId":1,"quantidade":2,"observacao":"sem cebola"},{"itemId":3,"quantidade":1}],
             "cupom":"BEMVINDO10","pagamento":{"forma":"DINHEIRO","trocoPara":100.00}}""";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private PedidoService pedidos;
    @MockitoBean
    private AvaliacaoService avaliacoes;

    @Test
    void criaPedidoNoFormatoDaEspecificacao() throws Exception {
        when(pedidos.criar(any(SolicitacaoPedido.class))).thenReturn(pedidoDoExemplo());

        mvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/pedidos/42"))
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.status").value("CRIADO"))
                .andExpect(jsonPath("$.restaurante.nome").value("Brasa Burger"))
                .andExpect(jsonPath("$.distanciaKm").value(6.33))
                .andExpect(jsonPath("$.itens[0].nome").value("Smash Duplo"))
                .andExpect(jsonPath("$.itens[0].totalItem").value(69.80))
                .andExpect(jsonPath("$.itens[1].observacao").doesNotExist())
                .andExpect(jsonPath("$.valores.subtotal").value(86.30))
                .andExpect(jsonPath("$.valores.taxaEntrega").value(10.20))
                .andExpect(jsonPath("$.valores.desconto").value(8.63))
                .andExpect(jsonPath("$.valores.total").value(87.87))
                .andExpect(jsonPath("$.pagamento.troco").value(12.13))
                .andExpect(jsonPath("$.criadoEm").value("2026-12-03T02:30:00Z"))
                .andExpect(jsonPath("$.historico[0].de").isEmpty())
                .andExpect(jsonPath("$.historico[0].para").value("CRIADO"))
                .andExpect(jsonPath("$.historico[0].ator").value("CLIENTE"));
    }

    @Test
    void valoresEnviadosPeloClienteSaoIgnorados() throws Exception { // T15
        when(pedidos.criar(any(SolicitacaoPedido.class))).thenReturn(pedidoDoExemplo());
        String comTotalFalso = PEDIDO.replace("\"clienteId\":1,", "\"clienteId\":1,\"total\":1.00,\"subtotal\":1.00,");

        mvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON).content(comTotalFalso))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.valores.total").value(87.87));

        ArgumentCaptor<SolicitacaoPedido> solicitacao = ArgumentCaptor.forClass(SolicitacaoPedido.class);
        verify(pedidos).criar(solicitacao.capture());
        assertThat(solicitacao.getValue().itens()).hasSize(2);
        assertThat(solicitacao.getValue().formaPagamento()).isEqualTo(FormaPagamento.DINHEIRO);
    }

    @Test
    void quantidadeAcimaDeVinteVira400() throws Exception {
        mvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(PEDIDO.replace("\"quantidade\":2", "\"quantidade\":21")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("itens[0].quantidade: deve ser menor que ou igual à 20"));
        verifyNoInteractions(pedidos);
    }

    @Test
    void pedidoSemItensVira400() throws Exception {
        mvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteId\":1,\"restauranteId\":1,\"enderecoId\":1,\"itens\":[],\"pagamento\":{\"forma\":\"PIX\"}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void regraVioladaNaCriacaoVira422() throws Exception {
        when(pedidos.criar(any())).thenThrow(new RestauranteFechadoException("Brasa Burger"));

        mvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Restaurante fechado"))
                .andExpect(jsonPath("$.instance").value("/api/v1/pedidos"));
    }

    @Test
    void cotacaoDevolveValoresEAvisos() throws Exception {
        Cotacao valores = Cotacao.calcular(dinheiro("86.30"), dinheiro("10.20"), dinheiro("10.20"));
        when(pedidos.cotar(any())).thenReturn(new CotacaoPedido(valores, dinheiro("6.33"), true, List.of()));

        mvc.perform(post("/api/v1/pedidos/cotacao").contentType(MediaType.APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(86.30))
                .andExpect(jsonPath("$.restauranteAberto").value(true))
                .andExpect(jsonPath("$.avisos").isEmpty());
    }

    @Test
    void cadaAcaoChamaATransicaoCorrespondente() throws Exception {
        Pedido pedido = pedidoDoExemplo();
        when(pedidos.avancar(any(), any())).thenReturn(pedido);

        mvc.perform(post("/api/v1/pedidos/42/confirmar")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/pedidos/42/iniciar-preparo")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/pedidos/42/despachar")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/pedidos/42/entregar")).andExpect(status().isOk());

        verify(pedidos).avancar(42L, AcaoPedido.CONFIRMAR);
        verify(pedidos).avancar(42L, AcaoPedido.INICIAR_PREPARO);
        verify(pedidos).avancar(42L, AcaoPedido.DESPACHAR);
        verify(pedidos).avancar(42L, AcaoPedido.ENTREGAR);
    }

    @Test
    void cancelarPedidoEmPreparoVira409() throws Exception { // T16
        when(pedidos.cancelar(42L, "Demorou demais"))
                .thenThrow(new TransicaoInvalidaException(42L, StatusPedido.EM_PREPARO, "cancelado"));

        mvc.perform(post("/api/v1/pedidos/42/cancelar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Demorou demais\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/erros/transicao-invalida"))
                .andExpect(jsonPath("$.detail").value("Pedido 42 está em EM_PREPARO e não pode ser cancelado."))
                .andExpect(jsonPath("$.instance").value("/api/v1/pedidos/42/cancelar"));
    }

    @Test
    void recusarSemMotivoVira400() throws Exception {
        mvc.perform(post("/api/v1/pedidos/42/recusar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(pedidos);
    }

    @Test
    void avaliaPedidoEntregue() throws Exception {
        Pedido pedido = pedidoDoExemplo();
        when(avaliacoes.avaliar(42L, 5, "Chegou quente!"))
                .thenReturn(comId(new Avaliacao(pedido, 5, "Chegou quente!", AGORA), 7L));

        mvc.perform(post("/api/v1/pedidos/42/avaliacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nota\":5,\"comentario\":\"Chegou quente!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pedidoId").value(42))
                .andExpect(jsonPath("$.nota").value(5));
    }

    @Test
    void avaliarPedidoNaoEntregueVira422() throws Exception { // T20
        when(avaliacoes.avaliar(42L, 5, null)).thenThrow(new RegraNegocioException("Só pedidos entregues podem ser avaliados."));

        mvc.perform(post("/api/v1/pedidos/42/avaliacao").contentType(MediaType.APPLICATION_JSON).content("{\"nota\":5}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void consultaPedido() throws Exception {
        when(pedidos.buscar(42L)).thenReturn(pedidoDoExemplo());

        mvc.perform(get("/api/v1/pedidos/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cupom").value("BEMVINDO10"));
    }

    private static Pedido pedidoDoExemplo() {
        Pedido pedido = new Pedido(comId(ana(), 1L), comId(brasaBurger(), 1L),
                "Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte", dinheiro("6.33"),
                new ValoresPedido(dinheiro("86.30"), dinheiro("10.20"), dinheiro("8.63"), dinheiro("87.87")),
                "BEMVINDO10", new PagamentoPedido(FormaPagamento.DINHEIRO, dinheiro("100.00")), AGORA);
        pedido.adicionarItem(1L, "Smash Duplo", dinheiro("34.90"), 2, "sem cebola");
        pedido.adicionarItem(3L, "Batata Rústica", dinheiro("16.50"), 1, null);
        pedido.mudarStatus(StatusPedido.CRIADO, AtorStatus.CLIENTE, AGORA);
        return comId(pedido, 42L);
    }
}
