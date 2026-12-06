package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.StatusLancamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    @Query("select l.chave from Lancamento l where l.conta.id = :contaId and l.data between :de and :ate")
    Set<String> chavesNoPeriodo(@Param("contaId") long contaId, @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    @Query("select l.chave from Lancamento l where l.conta.id = :contaId")
    Set<String> chavesDaConta(@Param("contaId") long contaId);

    @Query("""
            select l from Lancamento l
            where l.conta.id = :contaId
              and (:status is null or l.status = :status)
              and (:de is null or l.data >= :de)
              and (:ate is null or l.data <= :ate)
            order by l.data, l.id""")
    List<Lancamento> buscar(@Param("contaId") long contaId, @Param("status") StatusLancamento status,
                            @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    long countByImportacaoId(long importacaoId);
}
