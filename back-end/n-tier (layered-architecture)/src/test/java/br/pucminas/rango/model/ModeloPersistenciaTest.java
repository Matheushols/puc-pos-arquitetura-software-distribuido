package br.pucminas.rango.model;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static br.pucminas.rango.DadosDeTeste.pedidoSemItens;
import static br.pucminas.rango.DadosDeTeste.puc;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ModeloPersistenciaTest {

    @Autowired
    private TestEntityManager em;

    @Test
    void gravaELeRestauranteComItemDeCardapio() {
        Restaurante restaurante = em.persist(brasaBurger());
        ItemCardapio item = em.persist(smashDuplo(restaurante));
        em.flush();
        em.clear();

        Restaurante lido = em.find(Restaurante.class, restaurante.getId());
        ItemCardapio itemLido = em.find(ItemCardapio.class, item.getId());

        assertThat(lido.getCondicoesEntrega().getTaxaBase()).isEqualByComparingTo("5.00");
        assertThat(lido.getHorario().getFechamento()).hasHour(2);
        assertThat(lido.getNotaMedia()).isEqualByComparingTo("0");
        assertThat(itemLido.getPreco()).isEqualByComparingTo("34.90");
        assertThat(itemLido.pertenceAo(lido)).isTrue();
    }

    @Test
    void gravaELeClienteComEndereco() {
        Cliente cliente = em.persist(ana());
        Endereco endereco = em.persist(puc(cliente));
        em.flush();
        em.clear();

        Endereco lido = em.find(Endereco.class, endereco.getId());

        assertThat(lido.getLocalizacao().getLatitude()).isEqualByComparingTo("-19.9228");
        assertThat(lido.descricaoCompleta())
                .isEqualTo("Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte");
    }

    @Test
    void gravaELePedidoComItensHistoricoUsoDeCupomEAvaliacao() {
        Cliente cliente = em.persist(ana());
        Restaurante restaurante = em.persist(brasaBurger());
        ItemCardapio item = em.persist(smashDuplo(restaurante));
        Cupom cupom = em.persist(bemVindo10());

        Pedido pedido = pedidoSemItens(cliente, restaurante);
        pedido.adicionarItem(item.getId(), item.getNome(), item.getPreco(), 2, "sem cebola");
        pedido.mudarStatus(StatusPedido.CRIADO, AtorStatus.CLIENTE, AGORA);
        pedido.mudarStatus(StatusPedido.ENTREGUE, AtorStatus.RESTAURANTE, AGORA.plusSeconds(3600));
        em.persist(pedido);
        em.persist(new UsoCupom(cupom, cliente, pedido));
        em.persist(new Avaliacao(pedido, 5, "Chegou quente!", AGORA.plusSeconds(7200)));
        em.flush();
        em.clear();

        Pedido lido = em.find(Pedido.class, pedido.getId());

        assertThat(lido.getStatus()).isEqualTo(StatusPedido.ENTREGUE);
        assertThat(lido.getEntregueEm()).isEqualTo(AGORA.plusSeconds(3600));
        assertThat(lido.getValores().getTotal()).isEqualByComparingTo("87.87");
        assertThat(lido.getItens()).singleElement()
                .satisfies(i -> assertThat(i.totalItem()).isEqualByComparingTo(dinheiro("69.80")));
        assertThat(lido.getHistorico()).extracting(HistoricoStatus::getStatusNovo)
                .containsExactly(StatusPedido.CRIADO, StatusPedido.ENTREGUE);
        assertThat(lido.getHistorico().iterator().next().getStatusAnterior()).isNull();
    }
}
