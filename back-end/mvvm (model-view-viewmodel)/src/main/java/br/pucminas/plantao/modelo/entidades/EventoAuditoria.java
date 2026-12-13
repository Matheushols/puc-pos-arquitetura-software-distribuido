package br.pucminas.plantao.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Section 18, auditing: who did what and when. Insert only: the entity is immutable here, and the database user of
 * the application cannot update or delete the table.
 */
@Entity
@Immutable
@Table(name = "evento_auditoria")
public class EventoAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID atendimentoId;

    private UUID usuarioId;

    private String acao;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> detalhe;

    private Instant em;

    protected EventoAuditoria() {
    }

    public EventoAuditoria(UUID atendimentoId, UUID usuarioId, String acao, Map<String, Object> detalhe,
                           Instant em) {
        this.atendimentoId = atendimentoId;
        this.usuarioId = usuarioId;
        this.acao = acao;
        this.detalhe = Map.copyOf(detalhe);
        this.em = em;
    }

    public UUID getAtendimentoId() {
        return atendimentoId;
    }

    public UUID getUsuarioId() {
        return usuarioId;
    }

    public String getAcao() {
        return acao;
    }

    public Map<String, Object> getDetalhe() {
        return detalhe;
    }

    public Instant getEm() {
        return em;
    }
}
