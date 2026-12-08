package br.pucminas.pulso.financeiro.persistencia;

import br.pucminas.pulso.financeiro.dominio.Mensalidade;
import br.pucminas.pulso.financeiro.dominio.StatusMensalidade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MensalidadeRepository extends JpaRepository<Mensalidade, Long> {

    Optional<Mensalidade> findByMatriculaIdAndNumero(Long matriculaId, int numero);

    List<Mensalidade> findByAlunoIdOrderByVencimento(Long alunoId);

    List<Mensalidade> findByAlunoIdAndStatusIn(Long alunoId, Collection<StatusMensalidade> status);

    List<Mensalidade> findByStatusIn(Collection<StatusMensalidade> status);

    List<Mensalidade> findByMatriculaIdAndStatus(Long matriculaId, StatusMensalidade status);

    @Query("select max(m.numero) from Mensalidade m where m.matriculaId = :matriculaId")
    Optional<Integer> ultimoNumero(Long matriculaId);
}
