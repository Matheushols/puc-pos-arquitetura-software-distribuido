package br.pucminas.rango.business;

import br.pucminas.rango.business.excecao.RegraNegocioException;
import br.pucminas.rango.business.regras.PoliticaAvaliacao;
import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Avaliacao;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.persistence.AvaliacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvaliacaoServiceTest {

    @Mock
    private PedidoService pedidos;
    @Mock
    private AvaliacaoRepository avaliacoes;

    private AvaliacaoService service;
    private Restaurante restaurante;
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        service = new AvaliacaoService(pedidos, avaliacoes, new PoliticaAvaliacao(Duration.ofDays(7)),
                Clock.fixed(AGORA.plusSeconds(3600), ZoneOffset.UTC));
        restaurante = brasaBurger();
        pedido = pedidoSemItens(ana(), restaurante);
        pedido.mudarStatus(StatusPedido.ENTREGUE, AtorStatus.RESTAURANTE, AGORA);
        when(pedidos.buscar(42L)).thenReturn(pedido);
    }

    @Test
    void avaliaPedidoEntregueEAtualizaANotaDoRestaurante() { // T22
        restaurante.registrarAvaliacao(new BigDecimal("5.0"));
        restaurante.registrarAvaliacao(new BigDecimal("4.5"));
        when(avaliacoes.save(any(Avaliacao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Avaliacao avaliacao = service.avaliar(42L, 3, "Chegou frio");

        assertThat(avaliacao.getNota()).isEqualTo(3);
        assertThat(avaliacao.getCriadaEm()).isEqualTo(AGORA.plusSeconds(3600));
        assertThat(restaurante.getNotaMedia()).isEqualByComparingTo("4.0");
        assertThat(restaurante.getTotalAvaliacoes()).isEqualTo(3);
    }

    @Test
    void segundaAvaliacaoDoMesmoPedidoERecusada() { // T21
        when(avaliacoes.existsByPedidoId(42L)).thenReturn(true);

        assertThatThrownBy(() -> service.avaliar(42L, 5, null)).isInstanceOf(RegraNegocioException.class);
        verify(avaliacoes, never()).save(any());
        assertThat(restaurante.getTotalAvaliacoes()).isZero();
    }
}
