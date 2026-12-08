package br.pucminas.pulso.matriculas.persistencia;

import br.pucminas.pulso.matriculas.dominio.Aluno;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlunoRepository extends JpaRepository<Aluno, Long> {

    boolean existsByCpf(String cpf);

    boolean existsByCodigoCarteirinha(String codigoCarteirinha);
}
