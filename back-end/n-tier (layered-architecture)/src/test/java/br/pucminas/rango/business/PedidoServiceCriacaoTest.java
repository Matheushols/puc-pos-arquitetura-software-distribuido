package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.ItemSolicitado;
import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.excecao.CupomInvalidoException;
import br.pucminas.rango.business.excecao.ForaDoRaioException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.RestauranteFechadoException;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.HistoricoStatus;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.model.UsoCupom;
import br.pucminas.rango.persistence.PedidoRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static br.pucminas.rango.DadosDeTeste.pracaSete;
import static br.pucminas.rango.DadosDeTeste.sushiKaze;
import static br.pucminas.rango.business.CenarioPedido.relogioEm;
import static br.pucminas.rango.business.CenarioPedido.solicitacao;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PedidoServiceCriacaoTest {

    private static final Instant MEIO_DIA_EM_BH = Instant.parse("2026-12-03T15:00:00Z");
    private static final Instant VINTE_HORAS_EM_BH = Instant.parse("2026-12-03T23:00:00Z");

    private final CenarioPedido cenario = new CenarioPedido();
    private final PedidoRepository pedidos = mock(PedidoRepository.class);

    private PedidoService service(Instant agora) {
        return new PedidoService(cenario.cotador(relogioEm(agora)), pedidos, cenario.usosCupom,
                mock(ClienteService.class), mock(RestauranteService.class), new MaquinaEstadosPedido(), relogioEm(agora));
    }

    @Test
    void criaOPedidoDoExemploComOsValoresCalculadosNoServidor() {
        Pedido pedido = service(AGORA).criar(solicitacao("bemvindo10", FormaPagamento.DINHEIRO, dinheiro("100.00")));

        assertThat(pedido.getStatus()).isEqualTo(StatusPedido.CRIADO);
        assertThat(pedido.getDistanciaKm()).isEqualByComparingTo("6.33");
        assertThat(pedido.getValores().getSubtotal()).isEqualByComparingTo("86.30");
        assertThat(pedido.getValores().getTaxaEntrega()).isEqualByComparingTo("10.20");
        assertThat(pedido.getValores().getDesconto()).isEqualByComparingTo("8.63");
        assertThat(pedido.getValores().getTotal()).isEqualByComparingTo("87.87");
        assertThat(pedido.getPagamento().getTrocoPara()).isEqualByComparingTo("100.00");
        assertThat(pedido.getCupomCodigo()).isEqualTo("BEMVINDO10");
        assertThat(pedido.getEnderecoEntrega())
                .isEqualTo("Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte");
        assertThat(pedido.getHistorico()).singleElement().satisfies(h -> {
            assertThat(h.getStatusAnterior()).isNull();
            assertThat(h.getStatusNovo()).isEqualTo(StatusPedido.CRIADO);
            assertThat(h.getAtor()).isEqualTo(AtorStatus.CLIENTE);
        });
        verify(pedidos).save(pedido);
    }

    @Test
    void congelaNomeEPrecoDosItens() { // RN05
        Pedido pedido = service(AGORA).criar(solicitacao(null, FormaPagamento.PIX, null));

        assertThat(pedido.getItens()).extracting("nome", "precoUnitario", "quantidade", "observacao").containsExactly(
                tuple("Smash Duplo", dinheiro("34.90"), 2, "sem cebola"),
                tuple("Batata Rústica", dinheiro("16.50"), 1, null));
    }

    @Test
    void registraOUsoDoCupom() {
        service(AGORA).criar(solicitacao("BEMVINDO10", FormaPagamento.PIX, null));

        assertThat(cenario.bemVindo.getUsosRealizados()).isEqualTo(1);
        verify(cenario.usosCupom).save(any(UsoCupom.class));
    }

    @Test
    void ignoraTrocoQuandoOPagamentoNaoEEmDinheiro() {
        Pedido pedido = service(AGORA).criar(solicitacao(null, FormaPagamento.PIX, dinheiro("1.00")));

        assertThat(pedido.getPagamento().getTrocoPara()).isNull();
    }

    @Test
    void recusaPedidoComRestauranteFechado() {
        assertThatThrownBy(() -> service(MEIO_DIA_EM_BH).criar(solicitacao(null, FormaPagamento.PIX, null)))
                .isInstanceOf(RestauranteFechadoException.class);
        verify(pedidos, never()).save(any());
    }

    @Test
    void recusaEnderecoForaDoRaio() {
        Restaurante sushi = comId(sushiKaze(), 2L);
        ItemCardapio combo = comId(new ItemCardapio(sushi, "Combo 20 peças", null, "Combinados", dinheiro("79.90")), 5L);
        when(cenario.restaurantes.findById(2L)).thenReturn(Optional.of(sushi));
        when(cenario.itens.findAllById(any())).thenReturn(List.of(combo));
        SolicitacaoPedido doSushi = new SolicitacaoPedido(1L, 2L, 1L, List.of(new ItemSolicitado(5L, 1, null)),
                null, FormaPagamento.PIX, null);

        assertThatThrownBy(() -> service(VINTE_HORAS_EM_BH).criar(doSushi))
                .isInstanceOf(ForaDoRaioException.class)
                .hasMessage("O restaurante Sushi Kaze entrega até 5,0 km e o endereço está a 6,6 km.");
    }

    @Test
    void recusaCupomJaUsadoPeloCliente() { // T09
        when(cenario.usosCupom.existsByCupomIdAndClienteId(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> service(AGORA).criar(solicitacao("BEMVINDO10", FormaPagamento.PIX, null)))
                .isInstanceOf(CupomInvalidoException.class);
        assertThat(cenario.bemVindo.getUsosRealizados()).isZero();
    }

    @Test
    void recusaCupomInexistente() {
        assertThatThrownBy(() -> service(AGORA).criar(solicitacao("NAOEXISTE", FormaPagamento.PIX, null)))
                .isInstanceOf(CupomInvalidoException.class)
                .hasMessage("O cupom NAOEXISTE não pode ser usado: não existe.");
    }

    @Test
    void recusaTrocoMenorQueOTotal() { // T14
        assertThatThrownBy(() -> service(AGORA).criar(solicitacao(null, FormaPagamento.DINHEIRO, dinheiro("50.00"))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("troco");
    }

    @Test
    void enderecoDeOutroClienteNaoEEncontrado() {
        when(cenario.enderecos.findByIdAndClienteId(2L, 1L)).thenReturn(Optional.empty());
        SolicitacaoPedido outroEndereco = new SolicitacaoPedido(1L, 1L, 2L,
                List.of(new ItemSolicitado(1L, 1, null)), null, FormaPagamento.PIX, null);

        assertThatThrownBy(() -> service(AGORA).criar(outroEndereco)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void cotacaoComFreteGratisZeraATaxaSemGravar() {
        CotacaoPedido cotacao = service(AGORA).cotar(solicitacao("FRETEGRATIS", FormaPagamento.PIX, null));

        assertThat(cotacao.valores().subtotal()).isEqualByComparingTo("86.30");
        assertThat(cotacao.valores().taxaEntrega()).isEqualByComparingTo("10.20");
        assertThat(cotacao.valores().desconto()).isEqualByComparingTo("10.20");
        assertThat(cotacao.valores().total()).isEqualByComparingTo("86.30");
        assertThat(cotacao.distanciaKm()).isEqualByComparingTo("6.33");
        assertThat(cotacao.restauranteAberto()).isTrue();
        assertThat(cotacao.avisos()).isEmpty();
        verify(pedidos, never()).save(any());
    }

    @Test
    void cotacaoListaOQueImpediriaOPedidoEmVezDeFalhar() {
        when(cenario.enderecos.findByIdAndClienteId(1L, 1L)).thenReturn(Optional.of(comId(pracaSete(cenario.cliente), 1L)));

        CotacaoPedido cotacao = service(MEIO_DIA_EM_BH).cotar(solicitacao("NAOEXISTE", FormaPagamento.PIX, null));

        assertThat(cotacao.restauranteAberto()).isFalse();
        assertThat(cotacao.valores().taxaEntrega()).isEqualByComparingTo("5.24");
        assertThat(cotacao.valores().desconto()).isEqualByComparingTo("0.00");
        assertThat(cotacao.avisos()).containsExactly(
                "O restaurante Brasa Burger está fechado agora.",
                "O cupom NAOEXISTE não pode ser usado: não existe.");
    }

    @Test
    void historicoGuardaOMomentoEmUtc() {
        Pedido pedido = service(AGORA).criar(solicitacao(null, FormaPagamento.PIX, null));

        assertThat(pedido.getHistorico()).extracting(HistoricoStatus::getOcorridoEm).containsExactly(AGORA);
        assertThat(pedido.getCriadoEm()).isEqualTo(AGORA);
    }
}
