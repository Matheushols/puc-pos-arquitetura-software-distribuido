package br.pucminas.navalha.modelo.repositorios;

import br.pucminas.navalha.modelo.entidades.Salao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SalaoRepository extends JpaRepository<Salao, Long> {

    Optional<Salao> findBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);
}
