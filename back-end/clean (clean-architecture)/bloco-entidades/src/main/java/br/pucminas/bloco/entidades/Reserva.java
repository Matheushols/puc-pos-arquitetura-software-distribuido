package br.pucminas.bloco.entidades;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * A booking of a common area for a whole day. The rules that depend only on the booking live here (RN10, RN14);
 * one booking per area and day (RN11) and one per unit, area and month (RN12) depend on the other bookings and are
 * enforced by the use case through its ports.
 */
public final class Reserva implements Entidade {

    public static final int ANTECEDENCIA_MINIMA_DIAS = 3;
    public static final int ANTECEDENCIA_MAXIMA_DIAS = 60;
    public static final Duration PRAZO_CANCELAMENTO_SEM_CUSTO = Duration.ofHours(48);

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReservaId id;
    private final CondominioId condominio;
    private final UnidadeId unidade;
    private final AreaComum area;
    private final LocalDate dia;
    private final Instant criadaEm;
    private StatusReserva status;
    private Instant canceladaEm;

    private Reserva(ReservaId id, CondominioId condominio, UnidadeId unidade, AreaComum area, LocalDate dia,
                    Instant criadaEm, StatusReserva status, Instant canceladaEm) {
        this.id = Objects.requireNonNull(id, "id");
        this.condominio = Objects.requireNonNull(condominio, "condominio");
        this.unidade = Objects.requireNonNull(unidade, "unidade");
        this.area = Objects.requireNonNull(area, "area");
        this.dia = Objects.requireNonNull(dia, "dia");
        this.criadaEm = Objects.requireNonNull(criadaEm, "criadaEm");
        this.status = Objects.requireNonNull(status, "status");
        this.canceladaEm = canceladaEm;
    }

    /** RN10: the day must be 3 to 60 days ahead of {@code hoje}. */
    public static Reserva solicitar(ReservaId id, Unidade unidade, AreaComum area, LocalDate dia, LocalDate hoje,
                                    Instant agora) {
        long antecedencia = ChronoUnit.DAYS.between(hoje, dia);
        if (antecedencia < ANTECEDENCIA_MINIMA_DIAS || antecedencia > ANTECEDENCIA_MAXIMA_DIAS) {
            throw new AntecedenciaInvalida(antecedencia);
        }
        return new Reserva(id, unidade.condominio(), unidade.id(), area, dia, agora, StatusReserva.CONFIRMADA, null);
    }

    public static Reserva reconstituir(ReservaId id, CondominioId condominio, UnidadeId unidade, AreaComum area,
                                       LocalDate dia, Instant criadaEm, StatusReserva status, Instant canceladaEm) {
        return new Reserva(id, condominio, unidade, area, dia, criadaEm, status, canceladaEm);
    }

    /** RN14: free of charge up to 48 hours before the reserved day begins; after that the fee is kept. */
    public ResultadoCancelamento cancelar(Instant agora, ZoneId fuso) {
        LocalDate hoje = LocalDate.ofInstant(agora, fuso);
        if (statusEm(hoje) != StatusReserva.CONFIRMADA) throw new ReservaNaoCancelavel(id, statusEm(hoje));
        Instant limite = dia.atStartOfDay(fuso).toInstant().minus(PRAZO_CANCELAMENTO_SEM_CUSTO);
        this.canceladaEm = agora;
        if (agora.isAfter(limite)) {
            this.status = StatusReserva.CANCELADA_COM_TAXA;
            return ResultadoCancelamento.TAXA_MANTIDA;
        }
        this.status = StatusReserva.CANCELADA_SEM_CUSTO;
        return ResultadoCancelamento.SEM_CUSTO;
    }

    public StatusReserva statusEm(LocalDate hoje) {
        return status == StatusReserva.CONFIRMADA && hoje.isAfter(dia) ? StatusReserva.REALIZADA : status;
    }

    /** "Reserva: Salão de festas em 16/01/2027". */
    public String descricaoDaTaxa() {
        return "Reserva: " + area.nome() + " em " + dia.format(DIA_MES);
    }

    public ReservaId id() {
        return id;
    }

    public CondominioId condominio() {
        return condominio;
    }

    public UnidadeId unidade() {
        return unidade;
    }

    public AreaComum area() {
        return area;
    }

    public LocalDate dia() {
        return dia;
    }

    public Instant criadaEm() {
        return criadaEm;
    }

    public StatusReserva status() {
        return status;
    }

    public Instant canceladaEm() {
        return canceladaEm;
    }
}
