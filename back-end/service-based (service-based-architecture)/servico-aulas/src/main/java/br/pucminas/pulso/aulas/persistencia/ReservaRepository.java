package br.pucminas.pulso.aulas.persistencia;

import br.pucminas.pulso.aulas.dominio.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    List<Reserva> findByAulaId(Long aulaId);

    Optional<Reserva> findByAulaIdAndAlunoId(Long aulaId, Long alunoId);

    List<Reserva> findByAlunoIdOrderByCriadaEmDesc(Long alunoId);

    /** RN11: absences (no-shows and late cancellations) of a student in a period. */
    @Query("select count(r) from Reserva r where r.alunoId = :alunoId and r.faltaEm > :desde and r.faltaEm <= :ate")
    long faltasEntre(Long alunoId, Instant desde, Instant ate);
}
