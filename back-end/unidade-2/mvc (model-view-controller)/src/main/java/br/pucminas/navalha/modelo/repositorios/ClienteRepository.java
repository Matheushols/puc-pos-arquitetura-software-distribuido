package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findBySalaoIdAndEmail(Long salaoId, String email);
}
