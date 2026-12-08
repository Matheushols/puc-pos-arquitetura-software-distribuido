package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.AlunoEmDia;
import org.springframework.data.repository.Repository;

import java.util.Optional;

/** Reads financeiro.vw_aluno_em_dia. Only reads: the view belongs to Financeiro. */
public interface AlunoEmDiaRepository extends Repository<AlunoEmDia, Long> {

    Optional<AlunoEmDia> findById(Long alunoId);
}
