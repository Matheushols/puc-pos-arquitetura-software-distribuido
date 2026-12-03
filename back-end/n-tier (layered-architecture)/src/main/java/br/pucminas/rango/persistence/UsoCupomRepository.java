package br.pucminas.rango.persistence;

import br.pucminas.rango.model.UsoCupom;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsoCupomRepository extends JpaRepository<UsoCupom, Long> {

    boolean existsByCupomIdAndClienteId(Long cupomId, Long clienteId);

    @EntityGraph(attributePaths = "cupom")
    Optional<UsoCupom> findByPedidoId(Long pedidoId);
}
