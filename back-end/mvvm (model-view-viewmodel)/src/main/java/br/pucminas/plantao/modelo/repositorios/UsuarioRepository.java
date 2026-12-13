package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByLogin(String login);

    List<Usuario> findBySenhaHashIsNull();
}
