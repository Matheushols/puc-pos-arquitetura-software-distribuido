package br.pucminas.volta.notificacoes.persistencia;

import br.pucminas.volta.notificacoes.dominio.Notificacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificacaoRepository extends JpaRepository<Notificacao, UUID> {

    boolean existsByEventoIdAndUsuarioId(UUID eventoId, UUID usuarioId);

    List<Notificacao> findByUsuarioIdOrderByCriadaEmDesc(UUID usuarioId);

    /** SKIP LOCKED: two instances of the service never send the same notification at the same time. */
    @Query(value = """
            SELECT * FROM notificacao WHERE enviada_em IS NULL AND agendada_para <= :agora
            ORDER BY agendada_para LIMIT :lote FOR UPDATE SKIP LOCKED""", nativeQuery = true)
    List<Notificacao> travarProntas(Instant agora, int lote);
}
