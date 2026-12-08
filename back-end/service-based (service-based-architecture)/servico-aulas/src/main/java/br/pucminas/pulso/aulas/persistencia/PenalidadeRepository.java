package br.pucminas.pulso.aulas.persistencia;

import br.pucminas.pulso.aulas.dominio.PenalidadeReserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface PenalidadeRepository extends JpaRepository<PenalidadeReserva, Long> {

    @Query("select max(p.fim) from PenalidadeReserva p where p.alunoId = :alunoId and p.inicio <= :agora and p.fim > :agora")
    Optional<Instant> ativaAte(Long alunoId, Instant agora);
}
