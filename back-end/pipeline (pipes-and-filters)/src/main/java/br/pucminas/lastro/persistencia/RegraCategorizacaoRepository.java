package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.RegraCategorizacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RegraCategorizacaoRepository extends JpaRepository<RegraCategorizacao, Long> {

    List<RegraCategorizacao> findAllByOrderByPrioridadeAscIdAsc();

    @Query("select coalesce(max(r.prioridade), 0) from RegraCategorizacao r")
    int maiorPrioridade();
}
