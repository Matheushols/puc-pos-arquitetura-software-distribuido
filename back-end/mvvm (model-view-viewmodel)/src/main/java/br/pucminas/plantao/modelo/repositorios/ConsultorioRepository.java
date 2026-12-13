package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.Consultorio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConsultorioRepository extends JpaRepository<Consultorio, UUID> {

    List<Consultorio> findAllByOrderByNome();
}
