package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.ItemQuarentena;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItemQuarentenaRepository extends JpaRepository<ItemQuarentena, Long> {

    List<ItemQuarentena> findByImportacaoIdOrderByLinha(long importacaoId);
}
