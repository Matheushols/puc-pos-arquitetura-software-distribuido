package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * A booking. Dates, room type and price never change after creation (RN05, RN07); only the guest's data does,
 * and every change raises the version that the API exposes as the ETag.
 */
public class Reserva {

    private final String codigo;
    private final String parceiroId;
    private final String hotelId;
    private final String tipo;
    private final Estadia estadia;
    private final int adultos;
    private final List<DiariaReservada> diarias;
    private final Preco preco;
    private final Instant criadaEm;
    private Hospede hospede;
    private StatusReserva status;
    private long versao;
    private Cancelamento cancelamento;
    private BigDecimal multaNoShow;

    private Reserva(String codigo, String parceiroId, String hotelId, String tipo, Estadia estadia, int adultos,
                    Hospede hospede, Preco preco, StatusReserva status, long versao, Instant criadaEm,
                    Cancelamento cancelamento, BigDecimal multaNoShow) {
        this.codigo = Objects.requireNonNull(codigo);
        this.parceiroId = Objects.requireNonNull(parceiroId);
        this.hotelId = Objects.requireNonNull(hotelId);
        this.tipo = Objects.requireNonNull(tipo);
        this.estadia = Objects.requireNonNull(estadia);
        this.adultos = adultos;
        this.hospede = Objects.requireNonNull(hospede);
        this.preco = Objects.requireNonNull(preco);
        this.diarias = preco.diarias();
        this.status = Objects.requireNonNull(status);
        this.versao = versao;
        this.criadaEm = criadaEm;
        this.cancelamento = cancelamento;
        this.multaNoShow = multaNoShow;
    }

    public static Reserva nova(String codigo, String parceiroId, String hotelId, String tipo, Estadia estadia,
                               int adultos, Hospede hospede, Preco preco, Instant agora) {
        return new Reserva(codigo, parceiroId, hotelId, tipo, estadia, adultos, hospede, preco,
                StatusReserva.CONFIRMADA, 1, agora, null, null);
    }

    public static Reserva reconstituir(String codigo, String parceiroId, String hotelId, String tipo,
                                       Estadia estadia, int adultos, Hospede hospede, Preco preco,
                                       StatusReserva status, long versao, Instant criadaEm,
                                       Cancelamento cancelamento, BigDecimal multaNoShow) {
        return new Reserva(codigo, parceiroId, hotelId, tipo, estadia, adultos, hospede, preco, status, versao,
                criadaEm, cancelamento, multaNoShow);
    }

    public boolean podeSerCancelada() {
        return status == StatusReserva.CONFIRMADA;
    }

    public void cancelar(Cancelamento pedido) {
        exigirStatus(StatusReserva.CONFIRMADA, "cancelada");
        this.cancelamento = pedido;
        this.status = StatusReserva.CANCELADA;
        this.versao++;
    }

    /** RN07: replaces the guest's data, only if nobody changed the booking since {@code versaoEsperada}. */
    public void alterarHospede(Hospede novo, long versaoEsperada) {
        if (versaoEsperada != versao) {
            throw new VersaoDesatualizada(versao);
        }
        if (status != StatusReserva.CONFIRMADA && status != StatusReserva.HOSPEDADA) {
            throw new TransicaoNaoPermitida("Uma reserva %s não pode mais ser alterada.".formatted(rotulo()));
        }
        this.hospede = Objects.requireNonNull(novo);
        this.versao++;
    }

    public void registrarCheckIn(LocalDate hoje) {
        exigirStatus(StatusReserva.CONFIRMADA, "hospedada");
        if (hoje.isBefore(estadia.chegada())) {
            throw new TransicaoNaoPermitida("O check-in só pode ser feito a partir da data de chegada.");
        }
        this.status = StatusReserva.HOSPEDADA;
        this.versao++;
    }

    public void registrarCheckOut() {
        exigirStatus(StatusReserva.HOSPEDADA, "encerrada");
        this.status = StatusReserva.ENCERRADA;
        this.versao++;
    }

    /** RN06: a guest who never arrived pays the whole stay. */
    public void marcarNoShow() {
        exigirStatus(StatusReserva.CONFIRMADA, "marcada como no-show");
        this.multaNoShow = preco.total();
        this.status = StatusReserva.NO_SHOW;
        this.versao++;
    }

    public int noites() {
        return estadia.noites();
    }

    public DiariaReservada primeiraDiaria() {
        return diarias.getFirst();
    }

    private void exigirStatus(StatusReserva esperado, String acao) {
        if (status != esperado) {
            throw new TransicaoNaoPermitida("Uma reserva %s não pode ser %s.".formatted(rotulo(), acao));
        }
    }

    private String rotulo() {
        return status.name().toLowerCase().replace('_', '-');
    }

    public String codigo() { return codigo; }
    public String parceiroId() { return parceiroId; }
    public String hotelId() { return hotelId; }
    public String tipo() { return tipo; }
    public Estadia estadia() { return estadia; }
    public int adultos() { return adultos; }
    public Hospede hospede() { return hospede; }
    public List<DiariaReservada> diarias() { return diarias; }
    public Preco preco() { return preco; }
    public StatusReserva status() { return status; }
    public long versao() { return versao; }
    public Instant criadaEm() { return criadaEm; }
    public Cancelamento cancelamento() { return cancelamento; }
    public BigDecimal multaNoShow() { return multaNoShow; }
}
