package br.pucminas.volta.engajamento.persistencia;

import br.pucminas.volta.engajamento.dominio.CompraConfirmadaLocal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompraConfirmadaLocalRepository extends JpaRepository<CompraConfirmadaLocal, UUID> {

    @Query("""
            select coalesce(sum(c.valor), cast(0 as BigDecimal)) from CompraConfirmadaLocal c
            where c.usuarioId = :usuarioId and c.confirmadaEm > :desde""")
    BigDecimal totalDesde(UUID usuarioId, Instant desde);

    Optional<CompraConfirmadaLocal> findFirstByUsuarioIdOrderByConfirmadaEmAscCompraIdAsc(UUID usuarioId);

    @Query("""
            select new br.pucminas.volta.engajamento.persistencia.TotalDoUsuario(c.usuarioId, sum(c.valor))
            from CompraConfirmadaLocal c where c.confirmadaEm >= :inicio and c.confirmadaEm < :fim
            group by c.usuarioId""")
    List<TotalDoUsuario> totaisEntre(Instant inicio, Instant fim);
}
