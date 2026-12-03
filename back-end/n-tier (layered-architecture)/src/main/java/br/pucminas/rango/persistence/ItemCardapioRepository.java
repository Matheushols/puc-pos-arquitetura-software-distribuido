package br.pucminas.rango.persistence;

import br.pucminas.rango.model.ItemCardapio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemCardapioRepository extends JpaRepository<ItemCardapio, Long> {

    List<ItemCardapio> findByRestauranteIdAndDisponivelTrueOrderByCategoriaAscNomeAsc(Long restauranteId);

    Optional<ItemCardapio> findByIdAndRestauranteId(Long id, Long restauranteId);
}
