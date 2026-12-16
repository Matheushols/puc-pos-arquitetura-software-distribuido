package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.EstadiaInvalida;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.NoiteInventario;
import br.pucminas.hospeda.dominio.OpcaoAlternativa;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.dominio.Tarifa;
import br.pucminas.hospeda.dominio.TipoQuarto;
import br.pucminas.hospeda.persistencia.HotelRepository;
import br.pucminas.hospeda.persistencia.InventarioRepository;
import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * RF04: free units and price per room type. The answer is a shop window and may be cached for 30 s (section 9.7);
 * the booking checks the inventory again and is the source of truth.
 */
@Service
public class ServicoDisponibilidade {

    private final HotelRepository hoteis;
    private final InventarioRepository inventario;
    private final CalculadoraTarifa calculadora = new CalculadoraTarifa();
    private final int maximoNoites;

    ServicoDisponibilidade(HotelRepository hoteis, InventarioRepository inventario,
                           PropriedadesHospeda propriedades) {
        this.hoteis = hoteis;
        this.inventario = inventario;
        this.maximoNoites = propriedades.disponibilidade().maximoNoites();
    }

    @Transactional(readOnly = true)
    public Disponibilidade consultar(String hotelId, Estadia estadia, int adultos) {
        exigirPeriodoAceitavel(estadia);
        Hotel hotel = hoteis.buscar(hotelId).orElseThrow(() -> new RecursoInexistente("Hotel não encontrado."));
        return new Disponibilidade(hotelId, estadia, adultos, opcoes(hotel, estadia, adultos));
    }

    /** The other room types that still have a unit for the whole stay, suggested with a 409. */
    @Transactional(readOnly = true)
    public List<OpcaoAlternativa> alternativas(Hotel hotel, Estadia estadia, int adultos, String excetoTipo) {
        return opcoes(hotel, estadia, adultos).stream()
                .filter(o -> !o.tipo().codigo().equals(excetoTipo) && o.livres() > 0)
                .map(o -> new OpcaoAlternativa(o.tipo().codigo(), o.tipo().nome(), o.livres()))
                .toList();
    }

    /** API4 (section 19): no stay longer than the configured maximum, 30 nights. */
    public void exigirPeriodoAceitavel(Estadia estadia) {
        if (estadia.noites() > maximoNoites) {
            throw new EstadiaInvalida("O período máximo é de %d noites; o pedido tem %d."
                    .formatted(maximoNoites, estadia.noites()));
        }
    }

    private List<Disponibilidade.Opcao> opcoes(Hotel hotel, Estadia estadia, int adultos) {
        Map<String, List<NoiteInventario>> noites = inventario.noitesPorTipo(hotel.id(), estadia);
        Map<String, List<Tarifa>> tarifas = inventario.tarifasPorTipo(hotel.id(), estadia);
        List<Disponibilidade.Opcao> opcoes = new ArrayList<>();
        for (TipoQuarto tipo : hoteis.tipos(hotel.id())) {
            if (!tipo.comporta(adultos)) {
                continue;
            }
            List<NoiteInventario> doTipo = noites.getOrDefault(tipo.codigo(), List.of());
            Optional<Preco> preco = calculadora.calcular(estadia, tarifas.getOrDefault(tipo.codigo(), List.of()),
                    hotel.taxaServicoPct());
            if (doTipo.size() == estadia.noites() && preco.isPresent()) {
                opcoes.add(new Disponibilidade.Opcao(tipo, livresEmTodasAsNoites(doTipo), preco.get()));
            }
        }
        return opcoes;
    }

    private static int livresEmTodasAsNoites(List<NoiteInventario> noites) {
        return noites.stream().mapToInt(NoiteInventario::livres).min().orElse(0);
    }
}
