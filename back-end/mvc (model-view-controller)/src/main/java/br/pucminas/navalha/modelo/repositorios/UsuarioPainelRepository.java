package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.UsuarioPainel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioPainelRepository extends JpaRepository<UsuarioPainel, Long> {

    Optional<UsuarioPainel> findByEmailIgnoreCase(String email);

    List<UsuarioPainel> findBySenhaHashIsNull();
}
