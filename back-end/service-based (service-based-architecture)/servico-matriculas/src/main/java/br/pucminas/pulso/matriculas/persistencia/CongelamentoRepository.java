package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.Congelamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CongelamentoRepository extends JpaRepository<Congelamento, Long> {

    List<Congelamento> findByMatriculaIdOrderByInicio(Long matriculaId);

    /** Freezes in force on the given day, across all enrollments. */
    @Query("select c from Congelamento c where c.inicio <= :dia and c.fim >= :dia")
    List<Congelamento> emVigorNoDia(LocalDate dia);

    @Query("select c from Congelamento c where c.matriculaId = :matriculaId and c.inicio <= :dia and c.fim >= :dia")
    Optional<Congelamento> emVigor(Long matriculaId, LocalDate dia);
}
