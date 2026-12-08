package br.pucminas.pulso.financeiro.persistencia;

import br.pucminas.pulso.financeiro.dominio.MatriculaVigente;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Reads matriculas.vw_matricula_vigente. Only reads: the view belongs to Matriculas. */
public interface MatriculaVigenteRepository extends Repository<MatriculaVigente, Long> {

    List<MatriculaVigente> findAll();
}
