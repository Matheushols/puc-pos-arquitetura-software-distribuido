package br.pucminas.bloco.casosdeuso.portas;

import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Reserva;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.UnidadeId;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.Set;

public interface RepositorioReservas {

    /**
     * RN11: stores the booking only if the area is free on that day, atomically, even with simultaneous requests.
     * Returns {@code false} when another confirmed booking already holds the day.
     */
    boolean reservarSeLivre(Reserva reserva);

    /** Locks the booking until the end of the unit of work. */
    Optional<Reserva> porIdParaAtualizar(ReservaId id);

    void atualizar(Reserva reserva);

    /** RN12: a confirmed booking of this area by this unit in this month. */
    boolean unidadeJaReservouNoMes(UnidadeId unidade, AreaComum area, YearMonth mes);

    /** Days with a confirmed booking of the area, between {@code de} and {@code ate}, inclusive. */
    Set<LocalDate> diasOcupados(CondominioId condominio, AreaComum area, LocalDate de, LocalDate ate);
}
