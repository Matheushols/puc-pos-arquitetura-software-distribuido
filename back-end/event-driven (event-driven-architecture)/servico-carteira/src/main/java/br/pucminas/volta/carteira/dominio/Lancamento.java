package br.pucminas.volta.carteira.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** RN12: an entry is never edited. A correction is a new entry. */
@Entity
@Immutable
@Table(name = "lancamento")
public class Lancamento {

    @Id
    private UUID id;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    @Enumerated(EnumType.STRING)
    private TipoLancamento tipo;
    private BigDecimal valor;
    private String origem;
    /** The cashback, withdrawal or purchase this entry is about. */
    @Column(name = "referencia_id")
    private UUID referenciaId;
    /** The event that caused it, when it came from the broker. */
    @Column(name = "evento_origem")
    private UUID eventoOrigem;
    @Column(name = "criado_em")
    private Instant criadoEm;

    protected Lancamento() {
    }

    public Lancamento(UUID usuarioId, TipoLancamento tipo, BigDecimal valor, String origem, UUID referenciaId,
                      UUID eventoOrigem, Instant agora) {
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("Um lançamento tem valor positivo; o tipo diz o sentido.");
        }
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.valor = valor;
        this.origem = origem;
        this.referenciaId = referenciaId;
        this.eventoOrigem = eventoOrigem;
        this.criadoEm = agora;
    }

    public UUID id() {
        return id;
    }

    public UUID usuarioId() {
        return usuarioId;
    }

    public TipoLancamento tipo() {
        return tipo;
    }

    public BigDecimal valor() {
        return valor;
    }

    public String origem() {
        return origem;
    }

    public UUID referenciaId() {
        return referenciaId;
    }

    public Instant criadoEm() {
        return criadoEm;
    }
}
