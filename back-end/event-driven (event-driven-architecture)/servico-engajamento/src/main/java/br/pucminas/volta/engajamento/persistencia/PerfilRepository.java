package br.pucminas.volta.engajamento.persistencia;

import br.pucminas.volta.engajamento.dominio.PerfilEngajamento;
import br.pucminas.volta.eventos.engajamento.Nivel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PerfilRepository extends JpaRepository<PerfilEngajamento, UUID> {

    List<PerfilEngajamento> findByNivelNot(Nivel nivel);
}
