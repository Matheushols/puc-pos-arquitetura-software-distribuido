package br.pucminas.volta.antifraude.persistencia;

import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.StatusAnalise;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, UUID> {

    @Query("""
            select new br.pucminas.volta.antifraude.persistencia.ResumoDoUsuario(
                count(a), coalesce(sum(a.valor), cast(0 as BigDecimal)))
            from Avaliacao a where a.usuarioId = :usuarioId""")
    ResumoDoUsuario resumir(UUID usuarioId);

    /** The purchases of the user in the window (inicio, fim], for the fallback and to rebuild the Redis set. */
    @Query("""
            select a from Avaliacao a
            where a.usuarioId = :usuarioId and a.compradaEm > :inicio and a.compradaEm <= :fim""")
    List<Avaliacao> naJanela(UUID usuarioId, Instant inicio, Instant fim);

    List<Avaliacao> findByStatusAnaliseOrderByAvaliadaEm(StatusAnalise status);
}
