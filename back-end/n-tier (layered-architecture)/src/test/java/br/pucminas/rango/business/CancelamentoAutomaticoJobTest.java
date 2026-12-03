package br.pucminas.rango.business;

import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.persistence.ClienteRepository;
import br.pucminas.rango.persistence.ItemCardapioRepository;
import br.pucminas.rango.persistence.PedidoRepository;
import br.pucminas.rango.persistence.RestauranteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;

import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static br.pucminas.rango.DadosDeTeste.sushiKaze;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class CancelamentoAutomaticoJobTest {

    @Autowired
    private CancelamentoAutomaticoJob job;
    @Autowired
    private PedidoService pedidoService;
    @Autowired
    private PedidoRepository pedidos;
    @Autowired
    private ClienteRepository clientes;
    @Autowired
    private RestauranteRepository restaurantes;
    @Autowired
    private ItemCardapioRepository itens;

    @Test
    void cancelaSoOPedidoCriadoHaMaisDeDezMinutos() { // T19
        Cliente cliente = clientes.save(ana());
        ItemCardapio item = itemDo(brasaBurger());
        Instant agora = Instant.now();
        Long expirado = salvarPedido(cliente, item, StatusPedido.CRIADO, agora.minus(Duration.ofMinutes(11)));
        Long recente = salvarPedido(cliente, item, StatusPedido.CRIADO, agora.minus(Duration.ofMinutes(9)));
        Long confirmado = salvarPedido(cliente, item, StatusPedido.CONFIRMADO, agora.minus(Duration.ofMinutes(30)));

        assertThat(job.cancelarExpirados()).isEqualTo(1);

        Pedido cancelado = pedidoService.buscar(expirado);
        assertThat(cancelado.getStatus()).isEqualTo(StatusPedido.CANCELADO);
        assertThat(cancelado.getMotivoCancelamento()).isEqualTo("Restaurante não confirmou a tempo");
        assertThat(cancelado.getHistorico()).last().satisfies(h -> {
            assertThat(h.getStatusAnterior()).isEqualTo(StatusPedido.CRIADO);
            assertThat(h.getAtor()).isEqualTo(AtorStatus.SISTEMA);
        });
        assertThat(pedidoService.buscar(recente).getStatus()).isEqualTo(StatusPedido.CRIADO);
        assertThat(pedidoService.buscar(confirmado).getStatus()).isEqualTo(StatusPedido.CONFIRMADO);
    }

    @Test
    void segundaExecucaoNaoTemMaisNadaParaCancelar() {
        Cliente cliente = clientes.save(new Cliente("Bruno", "bruno@exemplo.com", "31988880000"));
        salvarPedido(cliente, itemDo(sushiKaze()), StatusPedido.CRIADO, Instant.now().minus(Duration.ofMinutes(15)));

        job.cancelarExpirados();

        assertThat(job.cancelarExpirados()).isZero();
    }

    private ItemCardapio itemDo(Restaurante restaurante) {
        return itens.save(smashDuplo(restaurantes.save(restaurante)));
    }

    private Long salvarPedido(Cliente cliente, ItemCardapio item, StatusPedido status, Instant criadoEm) {
        Pedido pedido = pedidoSemItens(cliente, item.getRestaurante(), criadoEm);
        pedido.adicionarItem(item.getId(), item.getNome(), item.getPreco(), 1, null);
        pedido.mudarStatus(status, AtorStatus.CLIENTE, criadoEm);
        return pedidos.save(pedido).getId();
    }
}
