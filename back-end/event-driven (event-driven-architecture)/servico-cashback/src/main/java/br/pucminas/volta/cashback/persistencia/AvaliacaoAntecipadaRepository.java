package br.pucminas.volta.cashback.persistencia;

import br.pucminas.volta.cashback.dominio.AvaliacaoAntecipada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AvaliacaoAntecipadaRepository extends JpaRepository<AvaliacaoAntecipada, UUID> {
}
