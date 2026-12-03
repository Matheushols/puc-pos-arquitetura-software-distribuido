package br.pucminas.rango.business;

import br.pucminas.rango.business.comando.ItemSolicitado;
import br.pucminas.rango.business.comando.SolicitacaoPedido;
import br.pucminas.rango.business.regras.CalculadoraEntrega;
import br.pucminas.rango.business.regras.HorarioFuncionamento;
import br.pucminas.rango.business.regras.PoliticaCupom;
import br.pucminas.rango.business.regras.ValidadorPedido;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.persistence.ClienteRepository;
import br.pucminas.rango.persistence.CupomRepository;
import br.pucminas.rango.persistence.EnderecoRepository;
import br.pucminas.rango.persistence.ItemCardapioRepository;
import br.pucminas.rango.persistence.RestauranteRepository;
import br.pucminas.rango.persistence.UsoCupomRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static br.pucminas.rango.DadosDeTeste.ana;
import static br.pucminas.rango.DadosDeTeste.batataRustica;
import static br.pucminas.rango.DadosDeTeste.bemVindo10;
import static br.pucminas.rango.DadosDeTeste.brasaBurger;
import static br.pucminas.rango.DadosDeTeste.comId;
import static br.pucminas.rango.DadosDeTeste.freteGratis;
import static br.pucminas.rango.DadosDeTeste.puc;
import static br.pucminas.rango.DadosDeTeste.smashDuplo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/**
 * The order of section 12.3: Ana, at PUC Minas, orders 2 Smash Duplo and 1 Batata Rustica
 * from Brasa Burger (6.33 km away), with a real {@link CotadorPedido} over mocked repositories.
 */
class CenarioPedido {

    final ClienteRepository clientes = mock(ClienteRepository.class);
    final EnderecoRepository enderecos = mock(EnderecoRepository.class);
    final ItemCardapioRepository itens = mock(ItemCardapioRepository.class);
    final CupomRepository cupons = mock(CupomRepository.class);
    final UsoCupomRepository usosCupom = mock(UsoCupomRepository.class);
    final RestauranteRepository restaurantes = mock(RestauranteRepository.class);

    final Cliente cliente = comId(ana(), 1L);
    final Restaurante restaurante = comId(brasaBurger(), 1L);
    final Endereco endereco = comId(puc(cliente), 1L);
    final ItemCardapio smash = comId(smashDuplo(restaurante), 1L);
    final ItemCardapio batata = comId(batataRustica(restaurante), 3L);
    final Cupom bemVindo = comId(bemVindo10(), 1L);
    final Cupom freteGratis = comId(freteGratis(), 2L);

    CenarioPedido() {
        lenient().when(clientes.findById(1L)).thenReturn(Optional.of(cliente));
        lenient().when(restaurantes.findById(1L)).thenReturn(Optional.of(restaurante));
        lenient().when(enderecos.findByIdAndClienteId(1L, 1L)).thenReturn(Optional.of(endereco));
        lenient().when(itens.findAllById(any())).thenReturn(List.of(smash, batata));
        lenient().when(cupons.findByCodigo(anyString())).thenReturn(Optional.empty());
        lenient().when(cupons.findByCodigo("BEMVINDO10")).thenReturn(Optional.of(bemVindo));
        lenient().when(cupons.findByCodigo("FRETEGRATIS")).thenReturn(Optional.of(freteGratis));
        lenient().when(usosCupom.existsByCupomIdAndClienteId(anyLong(), anyLong())).thenReturn(false);
    }

    CotadorPedido cotador(Clock relogio) {
        RestauranteService restauranteService = new RestauranteService(restaurantes, itens, enderecos,
                new HorarioFuncionamento(ZoneId.of("America/Sao_Paulo")), new CalculadoraEntrega(new BigDecimal("2.0")),
                relogio);
        return new CotadorPedido(clientes, enderecos, itens, cupons, usosCupom, restauranteService,
                new CalculadoraEntrega(new BigDecimal("2.0")), new PoliticaCupom(), new ValidadorPedido(), relogio);
    }

    static Clock relogioEm(Instant instante) {
        return Clock.fixed(instante, ZoneOffset.UTC);
    }

    static SolicitacaoPedido solicitacao(String cupom, FormaPagamento forma, BigDecimal trocoPara) {
        return new SolicitacaoPedido(1L, 1L, 1L,
                List.of(new ItemSolicitado(1L, 2, "sem cebola"), new ItemSolicitado(3L, 1, null)),
                cupom, forma, trocoPara);
    }
}
