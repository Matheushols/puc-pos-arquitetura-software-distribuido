package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Agendamento;
import br.pucminas.navalha.modelo.entidades.StatusAgendamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    /** Bookings of the given professionals in the given states that cross [desde, ate). */
    @Query("""
            select a from Agendamento a
            where a.profissional.id in :profissionais and a.status in :status
              and a.inicio < :ate and a.fim > :desde
            order by a.inicio""")
    List<Agendamento> queCruzam(Collection<Long> profissionais, Collection<StatusAgendamento> status,
                                Instant desde, Instant ate);

    /** RN05: how many bookings a professional has on the day, to pick the least busy one. */
    @Query("""
            select count(a) from Agendamento a
            where a.profissional.id = :profissionalId and a.status in :status
              and a.inicio >= :desde and a.inicio < :ate""")
    long contarNoPeriodo(Long profissionalId, Collection<StatusAgendamento> status, Instant desde, Instant ate);

    /** RN09: the starts of the client's no-shows in the salon since the given instant. */
    @Query("""
            select a.inicio from Agendamento a
            where a.cliente.id = :clienteId and a.status = br.pucminas.navalha.modelo.entidades.StatusAgendamento.FALTA
              and a.inicio >= :desde""")
    List<Instant> faltasDoClienteDesde(Long clienteId, Instant desde);

    Optional<Agendamento> findByTokenCancelamento(String token);

    @Query("select a from Agendamento a where a.id = :id and a.profissional.salao.id = :salaoId")
    Optional<Agendamento> doSalao(Long id, Long salaoId);

    /** RN10: bookings still waiting for the deposit that were created before the limit. */
    @Query("""
            select a from Agendamento a
            where a.status = br.pucminas.navalha.modelo.entidades.StatusAgendamento.AGUARDANDO_SINAL
              and a.criadoEm <= :limite""")
    List<Agendamento> aguardandoSinalCriadosAte(Instant limite);

    /** RF14: confirmed bookings that start inside the reminder window, were booked before it and got no reminder. */
    @Query("""
            select a.id from Agendamento a
            where a.status = br.pucminas.navalha.modelo.entidades.StatusAgendamento.CONFIRMADO
              and a.lembreteEnviadoEm is null
              and a.inicio > :agora and a.inicio <= :ate
              and a.criadoEm < :criadoAntesDe""")
    List<Long> semLembreteEntre(Instant agora, Instant ate, Instant criadoAntesDe);

    /** Section 11.3: finished bookings and no-shows of the salon in the month. */
    @Query("""
            select a from Agendamento a join fetch a.profissional p join fetch a.servico
            where p.salao.id = :salaoId and a.status in :status
              and a.inicio >= :desde and a.inicio < :ate""")
    List<Agendamento> doSalaoNoPeriodo(Long salaoId, Collection<StatusAgendamento> status, Instant desde, Instant ate);
}
