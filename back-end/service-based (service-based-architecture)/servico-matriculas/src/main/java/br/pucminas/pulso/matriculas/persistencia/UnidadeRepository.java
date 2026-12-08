package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.Unidade;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadeRepository extends JpaRepository<Unidade, Long> {

    boolean existsByNomeIgnoreCase(String nome);
}
