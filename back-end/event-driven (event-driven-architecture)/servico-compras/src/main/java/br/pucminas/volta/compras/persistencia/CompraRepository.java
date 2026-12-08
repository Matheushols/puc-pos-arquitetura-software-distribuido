package br.pucminas.volta.compras.persistencia;

import br.pucminas.volta.compras.dominio.Compra;
import br.pucminas.volta.compras.dominio.StatusCompra;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompraRepository extends JpaRepository<Compra, UUID> {

    Optional<Compra> findByLojaIdAndPedidoLoja(UUID lojaId, String pedidoLoja);

    List<Compra> findByUsuarioIdOrderByCompradaEmDesc(UUID usuarioId);

    List<Compra> findByStatusAndCompradaEmBeforeOrderByCompradaEm(StatusCompra status, Instant limite, Limit lote);
}
