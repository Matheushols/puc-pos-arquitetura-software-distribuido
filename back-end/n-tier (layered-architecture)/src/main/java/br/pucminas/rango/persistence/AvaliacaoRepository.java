package br.pucminas.rango.persistence;

import br.pucminas.rango.model.Avaliacao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    boolean existsByPedidoId(Long pedidoId);
}
