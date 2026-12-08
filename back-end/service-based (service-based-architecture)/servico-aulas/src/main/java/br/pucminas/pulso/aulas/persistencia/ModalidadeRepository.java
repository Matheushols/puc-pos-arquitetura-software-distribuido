package br.pucminas.pulso.aulas.persistencia;

import br.pucminas.pulso.aulas.dominio.Modalidade;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModalidadeRepository extends JpaRepository<Modalidade, Long> {

    boolean existsByNomeIgnoreCase(String nome);
}
