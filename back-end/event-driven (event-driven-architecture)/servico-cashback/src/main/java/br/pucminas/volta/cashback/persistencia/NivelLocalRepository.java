package br.pucminas.volta.cashback.persistencia;

import br.pucminas.volta.cashback.dominio.NivelLocal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface NivelLocalRepository extends JpaRepository<NivelLocal, UUID> {
}
