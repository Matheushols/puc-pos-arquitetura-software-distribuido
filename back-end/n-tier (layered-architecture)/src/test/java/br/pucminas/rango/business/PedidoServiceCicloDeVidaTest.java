package br.pucminas.rango.business;

import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.excecao.TransicaoInvalidaException;
import br.pucminas.rango.business.regras.AcaoPedido;
import br.pucminas.rango.business.regras.MaquinaEstadosPedido;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.HistoricoStatus;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.model.UsoCupom;
import br.pucminas.rango.persistence.PedidoRepository;
import br.pucminas.rango.persistence.UsoCupomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceCicloDeVidaTest {

    @Mock
    private CotadorPedido cotador;
    @Mock
    private PedidoRepository pedidos;
    @Mock
    private UsoCupomRepository usosCupom;
    @Mock
    private ClienteService clientes;
    @Mock
    private RestauranteService restaurantes;

    private PedidoService service;
    private Cliente cliente;
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        service = new PedidoService(cotador, pedidos, usosCupom, clientes, restaurantes,
                new MaquinaEstadosPedido(), Clock.fixed(AGORA.plusSeconds(60), ZoneOffset.UTC));
        cliente = comId(ana(), 1L);
        Restaurante restaurante = comId(brasaBurger(), 1L);
        pedido = comId(pedidoSemItens(cliente, restaurante), 42L);
        pedido.mudarStatus(StatusPedido.CRIADO, AtorStatus.CLIENTE, AGORA);
    }

    @Test
    void restauranteConduzOPedidoAteAEntrega() {
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        service.avancar(42L, AcaoPedido.CONFIRMAR);
        service.avancar(42L, AcaoPedido.INICIAR_PREPARO);
        service.avancar(42L, AcaoPedido.DESPACHAR);
        Pedido entregue = service.avancar(42L, AcaoPedido.ENTREGAR);

        assertThat(entregue.getStatus()).isEqualTo(StatusPedido.ENTREGUE);
        assertThat(entregue.getEntregueEm()).isEqualTo(AGORA.plusSeconds(60));
        assertThat(entregue.getHistorico()).extracting(HistoricoStatus::getStatusNovo).containsExactly(
                StatusPedido.CRIADO, StatusPedido.CONFIRMADO, StatusPedido.EM_PREPARO,
                StatusPedido.SAIU_PARA_ENTREGA, StatusPedido.ENTREGUE);
        assertThat(entregue.getHistorico()).extracting(HistoricoStatus::getAtor).containsExactly(
                AtorStatus.CLIENTE, AtorStatus.RESTAURANTE, AtorStatus.RESTAURANTE,
                AtorStatus.RESTAURANTE, AtorStatus.RESTAURANTE);
    }

    @Test
    void cancelarPedidoComCupomDevolveOUso() { // T18
        Cupom cupom = comId(bemVindo10(), 1L);
        cupom.registrarUso();
        UsoCupom uso = new UsoCupom(cupom, cliente, pedido);
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));
        when(usosCupom.findByPedidoId(42L)).thenReturn(Optional.of(uso));

        Pedido cancelado = service.cancelar(42L, "  Pedi errado  ");

        assertThat(cancelado.getStatus()).isEqualTo(StatusPedido.CANCELADO);
        assertThat(cancelado.getMotivoCancelamento()).isEqualTo("Pedi errado");
        assertThat(cupom.getUsosRealizados()).isZero();
        verify(usosCupom).delete(uso);
    }

    @Test
    void clienteNaoCancelaPedidoEmPreparo() { // T16
        pedido.mudarStatus(StatusPedido.EM_PREPARO, AtorStatus.RESTAURANTE, AGORA);
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.cancelar(42L, "Demorou demais"))
                .isInstanceOf(TransicaoInvalidaException.class)
                .hasMessage("Pedido 42 está em EM_PREPARO e não pode ser cancelado.");
        verifyNoInteractions(usosCupom);
    }

    @Test
    void restauranteRecusaPedidoCriadoComOAtorRestaurante() {
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        Pedido recusado = service.recusar(42L, "Sem ingredientes");

        assertThat(recusado.getHistorico()).last().satisfies(h -> {
            assertThat(h.getStatusNovo()).isEqualTo(StatusPedido.CANCELADO);
            assertThat(h.getAtor()).isEqualTo(AtorStatus.RESTAURANTE);
        });
    }

    @Test
    void restauranteNaoRecusaPedidoConfirmado() { // T17
        pedido.mudarStatus(StatusPedido.CONFIRMADO, AtorStatus.RESTAURANTE, AGORA);
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.recusar(42L, "Sem ingredientes")).isInstanceOf(TransicaoInvalidaException.class);
    }

    @Test
    void cancelamentoExigeMotivo() {
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        assertThatThrownBy(() -> service.cancelar(42L, "não")).isInstanceOf(RegraNegocioException.class);
        assertThat(pedido.getStatus()).isEqualTo(StatusPedido.CRIADO);
    }

    @Test
    void expirarCancelaComOAtorSistemaEOMotivoPadrao() {
        when(pedidos.findComDetalhesById(42L)).thenReturn(Optional.of(pedido));

        Pedido expirado = service.expirar(42L);

        assertThat(expirado.getMotivoCancelamento()).isEqualTo("Restaurante não confirmou a tempo");
        assertThat(expirado.getHistorico()).last().extracting(HistoricoStatus::getAtor).isEqualTo(AtorStatus.SISTEMA);
    }

    @Test
    void pedidoInexistenteGeraRecursoNaoEncontrado() {
        when(pedidos.findComDetalhesById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(7L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Pedido 7 não encontrado.");
    }

    @Test
    void filaDeRestauranteInexistenteNaoConsultaPedidos() {
        when(restaurantes.buscar(9L)).thenThrow(new RecursoNaoEncontradoException("Restaurante", 9L));

        assertThatThrownBy(() -> service.filaDoRestaurante(9L, StatusPedido.CRIADO, PageRequest.of(0, 20)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(pedidos, never()).buscarFila(9L, StatusPedido.CRIADO, PageRequest.of(0, 20));
    }
}
