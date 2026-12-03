package br.pucminas.rango.persistence;

import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.StatusPedido;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    /** Loads everything the order view needs, since open-in-view is disabled. */
    @EntityGraph(attributePaths = {"restaurante", "itens", "historico"})
    Optional<Pedido> findComDetalhesById(Long id);

    @EntityGraph(attributePaths = "restaurante")
    Page<Pedido> findByClienteIdOrderByCriadoEmDesc(Long clienteId, Pageable pagina);

    /** Restaurant queue, oldest first; every status when {@code status} is null. */
    @EntityGraph(attributePaths = "restaurante")
    @Query(value = """
            select p from Pedido p
            where p.restaurante.id = :restauranteId and (:status is null or p.status = :status)
            order by p.criadoEm""",
            countQuery = """
            select count(p) from Pedido p
            where p.restaurante.id = :restauranteId and (:status is null or p.status = :status)""")
    Page<Pedido> buscarFila(@Param("restauranteId") Long restauranteId,
                            @Param("status") StatusPedido status,
                            Pageable pagina);

    @Query("select p.id from Pedido p where p.status = :status and p.criadoEm < :limite")
    List<Long> buscarIdsPorStatusCriadosAntesDe(@Param("status") StatusPedido status,
                                                @Param("limite") Instant limite);
}
