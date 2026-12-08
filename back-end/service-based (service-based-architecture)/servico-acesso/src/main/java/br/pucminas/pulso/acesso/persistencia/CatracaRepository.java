package br.pucminas.pulso.acesso.persistencia;

import br.pucminas.pulso.acesso.dominio.Catraca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CatracaRepository extends JpaRepository<Catraca, Long> {

    Optional<Catraca> findByIdentificador(String identificador);

    boolean existsByIdentificador(String identificador);
}
