package br.pucminas.pulso.aulas.persistencia;

import br.pucminas.pulso.aulas.dominio.Aula;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AulaRepository extends JpaRepository<Aula, Long> {

    /**
     * Bumps the class version on commit, even when only its reservations change: two transactions that
     * read the same class to take or free a spot cannot both commit (optimistic lock, section 16).
     */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select a from Aula a where a.id = :id")
    Optional<Aula> buscarParaAlterarVagas(Long id);

    List<Aula> findByUnidadeIdAndInicioGreaterThanEqualAndInicioLessThanOrderByInicio(Long unidadeId, Instant de,
                                                                                      Instant ate);

    @Query("select a from Aula a where a.status = 'AGENDADA' and a.inicio <= :agora")
    List<Aula> agendadasQueJaComecaram(Instant agora);
}
