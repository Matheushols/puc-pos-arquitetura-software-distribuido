package br.pucminas.volta.carteira.persistencia;

import br.pucminas.volta.carteira.dominio.Lancamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LancamentoRepository extends JpaRepository<Lancamento, UUID> {

    boolean existsByEventoOrigemAndUsuarioId(UUID eventoOrigem, UUID usuarioId);

    @Query("""
            select new br.pucminas.volta.carteira.persistencia.SomaPorTipo(l.tipo, sum(l.valor), count(l))
            from Lancamento l where l.usuarioId = :usuarioId group by l.tipo""")
    List<SomaPorTipo> somarPorTipo(UUID usuarioId);

    @Query("select max(l.criadoEm) from Lancamento l where l.usuarioId = :usuarioId")
    Optional<Instant> ultimoLancamento(UUID usuarioId);

    List<Lancamento> findByUsuarioIdOrderByCriadoEmAsc(UUID usuarioId);
}
