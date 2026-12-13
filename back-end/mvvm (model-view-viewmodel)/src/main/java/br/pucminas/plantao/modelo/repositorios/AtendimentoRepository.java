package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AtendimentoRepository extends JpaRepository<Atendimento, UUID> {

    @Query("""
            select a from Atendimento a join fetch a.paciente left join fetch a.triagem
            where a.status in :status""")
    List<Atendimento> comPacientePorStatus(@Param("status") Collection<StatusAtendimento> status);

    @Query("select a from Atendimento a join fetch a.paciente left join fetch a.triagem where a.id = :id")
    Optional<Atendimento> comPaciente(@Param("id") UUID id);

    @Query("""
            select a from Atendimento a join fetch a.triagem
            where a.dataPlantao = :dia and a.chamadoEm is not null""")
    List<Atendimento> chamadosNoDia(@Param("dia") LocalDate dia);

    long countByDataPlantao(LocalDate dataPlantao);

    /** Two receptions never hand out the same ticket: ticket generation runs one transaction at a time. */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(7001)) trava", nativeQuery = true)
    long travarGeracaoDeSenhas();
}
