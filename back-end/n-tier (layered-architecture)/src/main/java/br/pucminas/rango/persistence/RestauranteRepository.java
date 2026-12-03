package br.pucminas.rango.persistence;

import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.Restaurante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RestauranteRepository extends JpaRepository<Restaurante, Long> {

    boolean existsByCnpj(String cnpj);

    /** All restaurants, or only the given category when it is not null. */
    @Query("select r from Restaurante r where :categoria is null or r.categoria = :categoria")
    List<Restaurante> buscarPorCategoria(@Param("categoria") CategoriaRestaurante categoria);
}
