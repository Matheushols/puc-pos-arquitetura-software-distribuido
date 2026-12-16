package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.ForaDoEscopo;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.dominio.RegraMinimoNoites;
import br.pucminas.hospeda.dominio.RequisicaoInvalida;
import br.pucminas.hospeda.dominio.TipoQuarto;
import br.pucminas.hospeda.dominio.TransicaoNaoPermitida;
import br.pucminas.hospeda.persistencia.HotelRepository;
import br.pucminas.hospeda.persistencia.InventarioRepository;
import br.pucminas.hospeda.persistencia.RegraMinimoNoitesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * RF01 and RF02: the hotel keeps its room types, inventory, rates and rules in one place. A hotel consumer only
 * manages its own hotel; another hotel's id answers 404, like a booking of another partner.
 */
@Service
public class ServicoGestao {

    private static final int MAXIMO_DIAS_POR_PEDIDO = 366;

    private final HotelRepository hoteis;
    private final InventarioRepository inventario;
    private final RegraMinimoNoitesRepository regras;
    private final Clock relogio;

    ServicoGestao(HotelRepository hoteis, InventarioRepository inventario, RegraMinimoNoitesRepository regras,
                  Clock relogio) {
        this.hoteis = hoteis;
        this.inventario = inventario;
        this.regras = regras;
        this.relogio = relogio;
    }

    /** Section 19, API5: the management routes are for hotels, and each hotel for its own data. */
    public Hotel hotelDe(Parceiro consumidor, String hotelId) {
        if (!consumidor.ehHotel()) {
            throw new ForaDoEscopo("As rotas de gestão são só para hotéis.");
        }
        if (!hotelId.equals(consumidor.hotelId())) {
            throw new RecursoInexistente("Hotel não encontrado.");
        }
        return hoteis.buscar(hotelId).orElseThrow(() -> new RecursoInexistente("Hotel não encontrado."));
    }

    @Transactional
    public Hotel atualizarHotel(Parceiro consumidor, Hotel dados) {
        hotelDe(consumidor, dados.id());
        hoteis.atualizar(dados);
        return dados;
    }

    public List<TipoQuarto> tipos(Parceiro consumidor, String hotelId) {
        return hoteis.tipos(hotelDe(consumidor, hotelId).id());
    }

    /** Creates or changes a room type. A smaller count may not go below what is already sold from today on. */
    @Transactional
    public TipoQuarto salvarTipo(Parceiro consumidor, TipoQuarto tipo) {
        Hotel hotel = hotelDe(consumidor, tipo.hotelId());
        LocalDate hoje = LocalDate.now(relogio.withZone(hotel.fuso()));
        if (inventario.noitesComMaisVendidosQue(hotel.id(), tipo.codigo(), hoje, tipo.quantidade()) > 0) {
            throw new TransicaoNaoPermitida("Há noites com mais de %d unidades vendidas desse tipo."
                    .formatted(tipo.quantidade()));
        }
        hoteis.salvarTipo(tipo);
        inventario.ajustarTotal(hotel.id(), tipo.codigo(), hoje, tipo.quantidade());
        return tipo;
    }

    @Transactional
    public void definirTarifa(Parceiro consumidor, String hotelId, String tipo, LocalDate de, LocalDate ate,
                              BigDecimal valor) {
        exigirTipo(consumidor, hotelId, tipo);
        exigirPeriodo(de, ate);
        inventario.definirTarifa(hotelId, tipo, de, ate, valor);
    }

    @Transactional
    public int definirVendas(Parceiro consumidor, String hotelId, String tipo, LocalDate de, LocalDate ate,
                             boolean fechadas) {
        exigirTipo(consumidor, hotelId, tipo);
        exigirPeriodo(de, ate);
        return inventario.definirVendasFechadas(hotelId, tipo, de, ate, fechadas);
    }

    public List<RegraMinimoNoites> regras(Parceiro consumidor, String hotelId) {
        return regras.doHotel(hotelDe(consumidor, hotelId).id());
    }

    @Transactional
    public RegraMinimoNoites criarRegra(Parceiro consumidor, String hotelId, LocalDate inicio, LocalDate fim,
                                        int minimo) {
        hotelDe(consumidor, hotelId);
        exigirPeriodo(inicio, fim);
        if (minimo < 2) {
            throw new RequisicaoInvalida("O mínimo de noites de uma regra precisa ser pelo menos 2.");
        }
        return regras.criar(hotelId, inicio, fim, minimo);
    }

    @Transactional
    public void removerRegra(Parceiro consumidor, String hotelId, long id) {
        hotelDe(consumidor, hotelId);
        regras.remover(hotelId, id);
    }

    private void exigirTipo(Parceiro consumidor, String hotelId, String tipo) {
        hotelDe(consumidor, hotelId);
        hoteis.tipo(hotelId, tipo).orElseThrow(() -> new RecursoInexistente("Tipo de quarto não encontrado."));
    }

    private static void exigirPeriodo(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new RequisicaoInvalida("O fim do período precisa ser igual ou posterior ao início.");
        }
        if (ChronoUnit.DAYS.between(de, ate) >= MAXIMO_DIAS_POR_PEDIDO) {
            throw new RequisicaoInvalida("Envie no máximo %d dias por pedido.".formatted(MAXIMO_DIAS_POR_PEDIDO));
        }
    }
}
