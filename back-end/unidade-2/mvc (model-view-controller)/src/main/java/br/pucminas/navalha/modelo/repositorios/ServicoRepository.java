package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Servico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServicoRepository extends JpaRepository<Servico, Long> {

    List<Servico> findBySalaoIdOrderByNome(Long salaoId);

    List<Servico> findBySalaoIdOrderById(Long salaoId);

    List<Servico> findBySalaoIdAndAtivoTrueOrderByNome(Long salaoId);

    Optional<Servico> findByIdAndSalaoId(Long id, Long salaoId);
}
