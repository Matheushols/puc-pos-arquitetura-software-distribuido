package br.pucminas.volta.cashback.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Section 7.4: Cashback's own copy of the level multiplier, owned by Engajamento and updated by
 * {@code NivelAlterado}. An older event never overwrites a newer level.
 */
@Entity
@Table(name = "nivel_local")
public class NivelLocal {

    public static final BigDecimal MULTIPLICADOR_INICIAL = new BigDecimal("1.00");

    @Id
    @Column(name = "usuario_id")
    private UUID usuarioId;
    private BigDecimal multiplicador;
    @Column(name = "atualizado_em")
    private Instant atualizadoEm;

    protected NivelLocal() {
    }

    public NivelLocal(UUID usuarioId, BigDecimal multiplicador, Instant atualizadoEm) {
        this.usuarioId = usuarioId;
        this.multiplicador = multiplicador;
        this.atualizadoEm = atualizadoEm;
    }

    public void atualizar(BigDecimal novoMultiplicador, Instant ocorridoEm) {
        if (ocorridoEm.isAfter(atualizadoEm)) {
            multiplicador = novoMultiplicador;
            atualizadoEm = ocorridoEm;
        }
    }

    public BigDecimal multiplicador() {
        return multiplicador;
    }
}
