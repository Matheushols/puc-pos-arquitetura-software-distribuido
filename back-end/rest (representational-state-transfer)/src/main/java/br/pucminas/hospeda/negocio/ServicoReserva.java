package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Cancelamento;
import br.pucminas.hospeda.dominio.CapacidadeExcedida;
import br.pucminas.hospeda.dominio.EstadiaInvalida;
import br.pucminas.hospeda.dominio.Hospede;
import br.pucminas.hospeda.dominio.Hotel;
import br.pucminas.hospeda.dominio.Parceiro;
import br.pucminas.hospeda.dominio.Preco;
import br.pucminas.hospeda.dominio.RecursoInexistente;
import br.pucminas.hospeda.dominio.Reserva;
import br.pucminas.hospeda.dominio.SemDisponibilidade;
import br.pucminas.hospeda.dominio.TipoQuarto;
import br.pucminas.hospeda.dominio.VersaoDesatualizada;
import br.pucminas.hospeda.persistencia.HotelRepository;
import br.pucminas.hospeda.persistencia.InventarioRepository;
import br.pucminas.hospeda.persistencia.RegraMinimoNoitesRepository;
import br.pucminas.hospeda.persistencia.ReservaRepository;
import br.pucminas.hospeda.webhooks.EventoReserva;
import br.pucminas.hospeda.webhooks.OutboxWebhooks;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** RF05 and RF06: creates, reads, changes and cancels bookings, under RN01 to RN08. */
@Service
public class ServicoReserva {

    private final HotelRepository hoteis;
    private final InventarioRepository inventario;
    private final RegraMinimoNoitesRepository regras;
    private final ReservaRepository reservas;
    private final ServicoDisponibilidade disponibilidade;
    private final OutboxWebhooks outbox;
    private final MeterRegistry metricas;
    private final Clock relogio;
    private final CalculadoraTarifa calculadora = new CalculadoraTarifa();
    private final PoliticaMinimoNoites minimoNoites = new PoliticaMinimoNoites();
    private final PoliticaCancelamento politicaCancelamento = new PoliticaCancelamento();

    ServicoReserva(HotelRepository hoteis, InventarioRepository inventario, RegraMinimoNoitesRepository regras,
                   ReservaRepository reservas, ServicoDisponibilidade disponibilidade, OutboxWebhooks outbox,
                   MeterRegistry metricas, Clock relogio) {
        this.hoteis = hoteis;
        this.inventario = inventario;
        this.regras = regras;
        this.reservas = reservas;
        this.disponibilidade = disponibilidade;
        this.outbox = outbox;
        this.metricas = metricas;
        this.relogio = relogio;
    }

    @Transactional
    public Reserva criar(Parceiro parceiro, PedidoDeReserva pedido) {
        Hotel hotel = hoteis.buscar(pedido.hotelId())
                .orElseThrow(() -> new RecursoInexistente("Hotel não encontrado."));
        TipoQuarto tipo = hoteis.tipo(hotel.id(), pedido.tipo())
                .orElseThrow(() -> new RecursoInexistente("Tipo de quarto não encontrado neste hotel."));
        validar(hotel, tipo, pedido);

        Preco preco = calculadora.calcular(pedido.estadia(), inventario.tarifasPorTipo(hotel.id(), pedido.estadia())
                        .getOrDefault(tipo.codigo(), List.of()), hotel.taxaServicoPct())
                .orElseThrow(() -> semDisponibilidade(hotel, pedido));
        if (inventario.consumir(hotel.id(), tipo.codigo(), pedido.estadia()) < pedido.estadia().noites()) {
            // Some night was full: the exception rolls back the nights already taken (RN02, all or nothing).
            throw semDisponibilidade(hotel, pedido);
        }

        Instant agora = relogio.instant();
        Reserva reserva = Reserva.nova(novoCodigo(), parceiro.id(), hotel.id(), tipo.codigo(), pedido.estadia(),
                pedido.adultos(), pedido.hospede(), preco, agora);
        reservas.inserir(reserva);
        avisar(reserva, EventoReserva.CRIADA, agora, Map.of(
                "hotel", reserva.hotelId(), "tipo", reserva.tipo(),
                "chegada", reserva.estadia().chegada().toString(), "saida", reserva.estadia().saida().toString(),
                "total", reserva.preco().total()));
        metricas.counter("hospeda.reservas.criadas", "parceiro", parceiro.id()).increment();
        return reserva;
    }

    @Transactional(readOnly = true)
    public Reserva buscar(Parceiro parceiro, String codigo) {
        Reserva reserva = reservas.buscar(codigo).orElseThrow(ServicoReserva::naoEncontrada);
        if (!parceiro.enxerga(reserva)) {
            // Section 18: 404 and not 403, so a guessed code reveals nothing.
            throw naoEncontrada();
        }
        return reserva;
    }

    @Transactional(readOnly = true)
    public List<Reserva> listar(Parceiro parceiro, String depoisDe, int limite) {
        return parceiro.ehHotel()
                ? reservas.doHotel(parceiro.hotelId(), depoisDe, limite)
                : reservas.doParceiro(parceiro.id(), depoisDe, limite);
    }

    /** RN07 with optimistic locking: the guest's data only, and only at the version the caller read. */
    @Transactional
    public Reserva alterarHospede(Parceiro parceiro, String codigo, long versaoEsperada,
                                  UnaryOperator<Hospede> alteracao) {
        Reserva reserva = buscar(parceiro, codigo);
        long versaoLida = reserva.versao();
        reserva.alterarHospede(alteracao.apply(reserva.hospede()), versaoEsperada);
        salvar(reserva, versaoLida);
        avisar(reserva, EventoReserva.ALTERADA, relogio.instant(), Map.of("status", reserva.status().name()));
        return reserva;
    }

    /** RN06: frees the nights and freezes the fee of the moment. */
    @Transactional
    public Reserva cancelar(Parceiro parceiro, String codigo, String motivo) {
        Reserva reserva = buscar(parceiro, codigo);
        Hotel hotel = hoteis.buscar(reserva.hotelId()).orElseThrow();
        Instant agora = relogio.instant();
        long versaoLida = reserva.versao();
        reserva.cancelar(new Cancelamento(agora, politicaCancelamento.multa(reserva, hotel, agora), motivo,
                parceiro.id()));
        salvar(reserva, versaoLida);
        inventario.liberar(reserva.hotelId(), reserva.tipo(), reserva.estadia());
        avisar(reserva, EventoReserva.CANCELADA, agora, Map.of("multa", reserva.cancelamento().multa()));
        metricas.counter("hospeda.reservas.canceladas", "parceiro", reserva.parceiroId()).increment();
        return reserva;
    }

    /** RN06, as shown to partners: the last minute without a fee, in the hotel's time zone (23:59). */
    public OffsetDateTime cancelamentoGratisAte(Reserva reserva) {
        Hotel hotel = hoteis.buscar(reserva.hotelId()).orElseThrow();
        return politicaCancelamento.fimDoPrazoGratuito(reserva, hotel).minusSeconds(60)
                .atZone(hotel.fuso()).toOffsetDateTime();
    }

    @Transactional
    public Reserva registrarCheckIn(Parceiro hotel, String codigo) {
        Reserva reserva = buscar(hotel, codigo);
        long versaoLida = reserva.versao();
        reserva.registrarCheckIn(LocalDate.now(relogio.withZone(fusoDo(reserva))));
        return salvarEAvisarStatus(reserva, versaoLida);
    }

    @Transactional
    public Reserva registrarCheckOut(Parceiro hotel, String codigo) {
        Reserva reserva = buscar(hotel, codigo);
        long versaoLida = reserva.versao();
        reserva.registrarCheckOut();
        return salvarEAvisarStatus(reserva, versaoLida);
    }

    /** RN06, no-show: the day after arrival without check-in. Returns the codes marked. */
    @Transactional
    public List<String> marcarNoShows(LocalDate hoje) {
        List<String> codigos = reservas.confirmadasComChegadaAntesDe(hoje);
        for (String codigo : codigos) {
            Reserva reserva = reservas.buscar(codigo).orElseThrow();
            long versaoLida = reserva.versao();
            reserva.marcarNoShow();
            salvar(reserva, versaoLida);
            avisar(reserva, EventoReserva.ALTERADA, relogio.instant(),
                    Map.of("status", reserva.status().name(), "multa", reserva.multaNoShow()));
        }
        return codigos;
    }

    private Reserva salvarEAvisarStatus(Reserva reserva, long versaoLida) {
        salvar(reserva, versaoLida);
        avisar(reserva, EventoReserva.ALTERADA, relogio.instant(), Map.of("status", reserva.status().name()));
        return reserva;
    }

    private void salvar(Reserva reserva, long versaoLida) {
        if (!reservas.atualizar(reserva, versaoLida)) {
            // Somebody saved between our read and our write.
            throw new VersaoDesatualizada(reservas.buscar(reserva.codigo()).map(Reserva::versao).orElse(0L));
        }
    }

    private void avisar(Reserva reserva, EventoReserva evento, Instant agora, Map<String, Object> dados) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("reserva", reserva.codigo());
        corpo.putAll(dados);
        outbox.registrar(reserva.parceiroId(), evento, corpo, agora);
    }

    private void validar(Hotel hotel, TipoQuarto tipo, PedidoDeReserva pedido) {
        disponibilidade.exigirPeriodoAceitavel(pedido.estadia());
        LocalDate hoje = LocalDate.now(relogio.withZone(hotel.fuso()));
        if (pedido.estadia().chegada().isBefore(hoje)) {
            throw new EstadiaInvalida("A data de chegada já passou.");
        }
        if (!tipo.comporta(pedido.adultos())) {
            throw new CapacidadeExcedida(tipo, pedido.adultos());
        }
        minimoNoites.verificar(pedido.estadia(), regras.doHotel(hotel.id()));
    }

    private SemDisponibilidade semDisponibilidade(Hotel hotel, PedidoDeReserva pedido) {
        metricas.counter("hospeda.reservas.sem.disponibilidade", "hotel", hotel.id()).increment();
        return new SemDisponibilidade(pedido.tipo(),
                disponibilidade.alternativas(hotel, pedido.estadia(), pedido.adultos(), pedido.tipo()));
    }

    private String novoCodigo() {
        String codigo;
        do {
            codigo = GeradorDeCodigo.novo();
        } while (reservas.existe(codigo));
        return codigo;
    }

    private java.time.ZoneId fusoDo(Reserva reserva) {
        return hoteis.buscar(reserva.hotelId()).orElseThrow().fuso();
    }

    private static RecursoInexistente naoEncontrada() {
        return new RecursoInexistente("Reserva não encontrada.");
    }
}
