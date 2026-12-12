package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Bloqueio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BloqueioRepository extends JpaRepository<Bloqueio, Long> {

    @Query("""
            select b from Bloqueio b
            where b.profissional.id in :profissionais and b.inicio < :ate and b.fim > :desde""")
    List<Bloqueio> queCruzam(Collection<Long> profissionais, Instant desde, Instant ate);

    @Query("""
            select b from Bloqueio b join fetch b.profissional p
            where p.salao.id = :salaoId and b.fim > :desde
            order by b.inicio""")
    List<Bloqueio> doSalaoAPartirDe(Long salaoId, Instant desde);

    @Query("select b from Bloqueio b where b.id = :id and b.profissional.salao.id = :salaoId")
    Optional<Bloqueio> doSalao(Long id, Long salaoId);
}
