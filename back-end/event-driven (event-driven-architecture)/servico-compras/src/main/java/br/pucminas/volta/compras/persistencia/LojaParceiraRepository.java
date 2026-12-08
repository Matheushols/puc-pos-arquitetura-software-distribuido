package br.pucminas.volta.compras.persistencia;

import br.pucminas.volta.compras.dominio.LojaParceira;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface LojaParceiraRepository extends JpaRepository<LojaParceira, UUID> {
}
