package br.pucminas.volta.carteira.persistencia;

import br.pucminas.volta.carteira.dominio.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    boolean existsByEmailHash(String emailHash);

    boolean existsByCodigoIndicacao(String codigoIndicacao);

    Optional<Usuario> findByCodigoIndicacao(String codigoIndicacao);

    /** Every change to a user's money locks the user first, so entries and withdrawals of one user never interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> travar(UUID id);
}
