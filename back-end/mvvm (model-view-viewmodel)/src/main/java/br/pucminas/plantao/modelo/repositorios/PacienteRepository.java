package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.Paciente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PacienteRepository extends JpaRepository<Paciente, UUID> {

    Optional<Paciente> findByCpfHash(String cpfHash);
}
