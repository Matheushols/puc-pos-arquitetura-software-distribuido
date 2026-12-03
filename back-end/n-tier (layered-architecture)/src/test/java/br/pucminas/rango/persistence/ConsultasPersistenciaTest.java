package br.pucminas.rango.persistence;

import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.StatusPedido;
import br.pucminas.rango.model.UsoCupom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.batataRustica;
import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static br.pucminas.rango.DadosDeTeste.sushiKaze;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ConsultasPersistenciaTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private PedidoRepository pedidos;
    @Autowired
    private RestauranteRepository restaurantes;
    @Autowired
    private ItemCardapioRepository itens;
    @Autowired
    private UsoCupomRepository usosCupom;

    private Cliente cliente;
    private Restaurante brasa;

    @BeforeEach
    void preparar() {
        cliente = em.persist(ana());
        brasa = em.persist(brasaBurger());
    }

    @Test
    void filaDoRestauranteFiltraPorStatusEOrdenaDoMaisAntigo() {
        Pedido antigo = persistirPedido(StatusPedido.CRIADO, AGORA.minusSeconds(120));
        Pedido recente = persistirPedido(StatusPedido.CRIADO, AGORA);
        persistirPedido(StatusPedido.CONFIRMADO, AGORA);

        var fila = pedidos.buscarFila(brasa.getId(), StatusPedido.CRIADO, PageRequest.of(0, 20));

        assertThat(fila.getTotalElements()).isEqualTo(2);
        assertThat(fila.getContent()).extracting(Pedido::getId).containsExactly(antigo.getId(), recente.getId());
    }

    @Test
    void filaSemStatusTrazTodosOsPedidosDoRestaurante() {
        persistirPedido(StatusPedido.CRIADO, AGORA);
        persistirPedido(StatusPedido.ENTREGUE, AGORA);

        assertThat(pedidos.buscarFila(brasa.getId(), null, PageRequest.of(0, 20)).getTotalElements()).isEqualTo(2);
    }

    @Test
    void encontraPedidosCriadosAntesDoLimite() {
        Pedido expirado = persistirPedido(StatusPedido.CRIADO, AGORA.minusSeconds(11 * 60));
        persistirPedido(StatusPedido.CRIADO, AGORA);
        persistirPedido(StatusPedido.CONFIRMADO, AGORA.minusSeconds(11 * 60));

        assertThat(pedidos.buscarIdsPorStatusCriadosAntesDe(StatusPedido.CRIADO, AGORA.minusSeconds(600)))
                .containsExactly(expirado.getId());
    }

    @Test
    void carregaPedidoComItensEHistoricoNaMesmaConsulta() {
        Pedido pedido = persistirPedido(StatusPedido.CRIADO, AGORA);
        em.clear();

        Pedido lido = pedidos.findComDetalhesById(pedido.getId()).orElseThrow();
        em.clear(); // detached: lazy loading would fail from here on

        assertThat(lido.getItens()).hasSize(1);
        assertThat(lido.getHistorico()).hasSize(1);
        assertThat(lido.getRestaurante().getNome()).isEqualTo("Brasa Burger");
    }

    @Test
    void filtraRestaurantesPorCategoriaOpcional() {
        em.persist(sushiKaze());

        assertThat(restaurantes.buscarPorCategoria(null)).hasSize(2);
        assertThat(restaurantes.buscarPorCategoria(CategoriaRestaurante.JAPONESA))
                .extracting(Restaurante::getNome).containsExactly("Sushi Kaze");
    }

    @Test
    void cardapioTrazSoItensDisponiveis() {
        em.persist(smashDuplo(brasa));
        ItemCardapio esgotado = em.persist(batataRustica(brasa));
        esgotado.alterarDisponibilidade(false);
        em.flush();

        assertThat(itens.findByRestauranteIdAndDisponivelTrueOrderByCategoriaAscNomeAsc(brasa.getId()))
                .extracting(ItemCardapio::getNome).containsExactly("Smash Duplo");
    }

    @Test
    void bancoImpedeQueOMesmoClienteUseOCupomDuasVezes() {
        Cupom cupom = em.persist(bemVindo10());
        Pedido primeiro = persistirPedido(StatusPedido.CRIADO, AGORA);
        Pedido segundo = persistirPedido(StatusPedido.CRIADO, AGORA);
        usosCupom.saveAndFlush(new UsoCupom(cupom, cliente, primeiro));

        assertThat(usosCupom.existsByCupomIdAndClienteId(cupom.getId(), cliente.getId())).isTrue();
        assertThatThrownBy(() -> usosCupom.saveAndFlush(new UsoCupom(cupom, cliente, segundo)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Pedido persistirPedido(StatusPedido status, Instant criadoEm) {
        ItemCardapio item = em.persist(smashDuplo(brasa));
        Pedido pedido = pedidoSemItens(cliente, brasa, criadoEm);
        pedido.adicionarItem(item.getId(), item.getNome(), item.getPreco(), 1, null);
        pedido.mudarStatus(status, AtorStatus.CLIENTE, criadoEm);
        return em.persistFlushFind(pedido);
    }
}
