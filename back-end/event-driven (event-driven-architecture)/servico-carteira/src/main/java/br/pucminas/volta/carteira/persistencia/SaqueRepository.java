package br.pucminas.volta.carteira.persistencia;

import br.pucminas.volta.carteira.dominio.Saque;
import br.pucminas.volta.carteira.dominio.StatusSaque;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaqueRepository extends JpaRepository<Saque, UUID> {

    boolean existsByUsuarioIdAndStatusIn(UUID usuarioId, Collection<StatusSaque> status);

    Optional<Saque> findByIdPix(String idPix);

    List<Saque> findByStatusOrderBySolicitadoEm(StatusSaque status, Limit lote);

    List<Saque> findByUsuarioIdOrderBySolicitadoEmDesc(UUID usuarioId);
}
