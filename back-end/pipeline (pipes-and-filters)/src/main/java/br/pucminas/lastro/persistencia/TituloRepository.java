package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.Titulo;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TituloRepository extends JpaRepository<Titulo, Long> {

    /** The snapshot the reconciler receives: open bills with their contacts' aliases. */
    @EntityGraph(attributePaths = "contato")
    List<Titulo> findByStatus(StatusTitulo status);

    @EntityGraph(attributePaths = "contato")
    @Query("""
            select t from Titulo t
            where (:status is null or t.status = :status)
              and (:venceDe is null or t.vencimento >= :venceDe)
              and (:venceAte is null or t.vencimento <= :venceAte)
            order by t.vencimento, t.id""")
    List<Titulo> buscar(@Param("status") StatusTitulo status, @Param("venceDe") LocalDate venceDe,
                        @Param("venceAte") LocalDate venceAte);
}
