package br.pucminas.volta.cashback.persistencia;

import br.pucminas.volta.cashback.dominio.CreditoCashback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditoCashbackRepository extends JpaRepository<CreditoCashback, UUID> {

    Optional<CreditoCashback> findByCompraId(UUID compraId);

    boolean existsByCompraId(UUID compraId);

    List<CreditoCashback> findByUsuarioIdOrderByCriadoEmDesc(UUID usuarioId);
}
