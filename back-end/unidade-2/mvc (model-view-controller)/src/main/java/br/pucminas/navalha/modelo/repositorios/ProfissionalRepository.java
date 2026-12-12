package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Profissional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProfissionalRepository extends JpaRepository<Profissional, Long> {

    List<Profissional> findBySalaoIdOrderByNome(Long salaoId);

    List<Profissional> findBySalaoIdOrderById(Long salaoId);

    List<Profissional> findBySalaoIdAndAtivoTrueOrderByNome(Long salaoId);

    Optional<Profissional> findByIdAndSalaoId(Long id, Long salaoId);

    @Query("""
            select p from Profissional p join p.servicos s
            where s.id = :servicoId and p.ativo = true
            order by p.nome""")
    List<Profissional> ativosQueFazem(Long servicoId);
}
