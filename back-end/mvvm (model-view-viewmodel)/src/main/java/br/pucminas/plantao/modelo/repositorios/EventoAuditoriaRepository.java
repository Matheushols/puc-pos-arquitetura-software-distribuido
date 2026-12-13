package br.pucminas.plantao.modelo.repositorios;

import br.pucminas.plantao.modelo.entidades.EventoAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventoAuditoriaRepository extends JpaRepository<EventoAuditoria, Long> {

    List<EventoAuditoria> findByAtendimentoIdOrderByEm(UUID atendimentoId);
}
