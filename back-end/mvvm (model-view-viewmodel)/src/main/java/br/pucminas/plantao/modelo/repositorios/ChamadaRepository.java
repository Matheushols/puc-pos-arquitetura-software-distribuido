package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.Chamada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChamadaRepository extends JpaRepository<Chamada, UUID> {

    List<Chamada> findTop6ByOrderByEmDesc();

    List<Chamada> findByAtendimentoIdOrderByEm(UUID atendimentoId);
}
