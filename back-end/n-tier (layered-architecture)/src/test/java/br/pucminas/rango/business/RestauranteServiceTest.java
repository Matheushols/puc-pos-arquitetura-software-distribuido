package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.NovoRestaurante;
import br.pucminas.rango.business.excecao.RecursoDuplicadoException;
import br.pucminas.rango.business.excecao.RecursoNaoEncontradoException;
import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.business.regras.HorarioFuncionamento;
import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.persistence.EnderecoRepository;
import br.pucminas.rango.persistence.ItemCardapioRepository;
import br.pucminas.rango.persistence.RestauranteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.AGORA;
import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.batataRustica;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.cantinaPampulha;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.puc;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static br.pucminas.rango.DadosDeTeste.sushiKaze;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestauranteServiceTest {

    @Mock
    private RestauranteRepository restaurantes;
    @Mock
    private ItemCardapioRepository itens;
    @Mock
    private EnderecoRepository enderecos;

    private RestauranteService service;
    private Restaurante brasa;

    @BeforeEach
    void preparar() {
        service = new RestauranteService(restaurantes, itens, enderecos,
                new HorarioFuncionamento(ZoneId.of("America/Sao_Paulo")),
                new CalculadoraEntrega(new BigDecimal("2.0")),
                Clock.fixed(AGORA, ZoneOffset.UTC));
        brasa = comId(brasaBurger(), 1L);
    }

    @Test
    void buscaRestaurantesQueEntregamNoEnderecoDoMaisPertoParaOMaisLonge() {
        when(enderecos.findById(1L)).thenReturn(Optional.of(puc(ana())));
        when(restaurantes.buscarPorCategoria(null)).thenReturn(List.of(cantinaPampulha(), sushiKaze(), brasa));

        var resultado = service.buscarQueEntregamEm(1L, null, false, PageRequest.of(0, 20));

        assertThat(resultado.getTotalElements()).isEqualTo(2); // Sushi Kaze is 6.63 km away with a 5 km radius
        RestauranteProximo primeiro = resultado.getContent().get(0);
        assertThat(primeiro.restaurante().getNome()).isEqualTo("Brasa Burger");
        assertThat(CalculadoraEntrega.arredondar(primeiro.distanciaKm())).isEqualByComparingTo("6.33");
        assertThat(primeiro.taxaEntrega()).isEqualByComparingTo("10.20");
        assertThat(primeiro.aberto()).isTrue();
        RestauranteProximo segundo = resultado.getContent().get(1);
        assertThat(segundo.restaurante().getNome()).isEqualTo("Cantina Pampulha");
        assertThat(segundo.taxaEntrega()).isEqualByComparingTo("10.78");
        assertThat(segundo.aberto()).isFalse();
    }

    @Test
    void apenasAbertosEscondeOsFechados() {
        when(enderecos.findById(1L)).thenReturn(Optional.of(puc(ana())));
        when(restaurantes.buscarPorCategoria(CategoriaRestaurante.ITALIANA)).thenReturn(List.of(cantinaPampulha()));

        var resultado = service.buscarQueEntregamEm(1L, CategoriaRestaurante.ITALIANA, true, PageRequest.of(0, 20));

        assertThat(resultado.getContent()).isEmpty();
    }

    @Test
    void paginaOResultado() {
        when(enderecos.findById(1L)).thenReturn(Optional.of(puc(ana())));
        when(restaurantes.buscarPorCategoria(null)).thenReturn(List.of(cantinaPampulha(), brasa));

        var segundaPagina = service.buscarQueEntregamEm(1L, null, false, PageRequest.of(1, 1));

        assertThat(segundaPagina.getTotalElements()).isEqualTo(2);
        assertThat(segundaPagina.getContent()).extracting(p -> p.restaurante().getNome()).containsExactly("Cantina Pampulha");
    }

    @Test
    void enderecoInexistenteGeraRecursoNaoEncontrado() {
        when(enderecos.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarQueEntregamEm(9L, null, false, PageRequest.of(0, 20)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Endereço 9 não encontrado.");
    }

    @Test
    void naoCadastraDoisRestaurantesComOMesmoCnpj() {
        when(restaurantes.existsByCnpj("11222333000181")).thenReturn(true);
        NovoRestaurante novo = new NovoRestaurante("Outro", "11222333000181", CategoriaRestaurante.LANCHES,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
                LocalTime.NOON, LocalTime.MIDNIGHT);

        assertThatThrownBy(() -> service.cadastrar(novo)).isInstanceOf(RecursoDuplicadoException.class);
        verify(restaurantes, never()).save(any());
    }

    @Test
    void pausarDeixaORestauranteFechadoERetomarReabre() {
        when(restaurantes.findById(1L)).thenReturn(Optional.of(brasa));

        service.pausar(1L);
        assertThat(service.estaAberto(brasa)).isFalse();

        service.retomar(1L);
        assertThat(service.estaAberto(brasa)).isTrue();
    }

    @Test
    void cardapioAgrupaOsItensPorCategoria() {
        ItemCardapio batata = batataRustica(brasa);
        ItemCardapio smash = smashDuplo(brasa);
        when(restaurantes.findById(1L)).thenReturn(Optional.of(brasa));
        when(itens.findByRestauranteIdAndDisponivelTrueOrderByCategoriaAscNomeAsc(1L)).thenReturn(List.of(batata, smash));

        assertThat(service.cardapio(1L)).containsExactly(
                new SecaoCardapio("Acompanhamentos", List.of(batata)),
                new SecaoCardapio("Burgers", List.of(smash)));
    }

    @Test
    void marcarItemDeOutroRestauranteGeraRecursoNaoEncontrado() {
        when(itens.findByIdAndRestauranteId(5L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.alterarDisponibilidade(1L, 5L, false))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }
}
