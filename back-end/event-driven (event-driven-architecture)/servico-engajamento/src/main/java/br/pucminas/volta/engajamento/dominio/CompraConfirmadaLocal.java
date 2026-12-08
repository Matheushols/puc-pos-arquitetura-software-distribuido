package br.pucminas.volta.engajamento.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What Engajamento keeps of a {@code CompraConfirmada}. */
@Entity
@Table(name = "compra_confirmada_local")
public class CompraConfirmadaLocal {

    @Id
    @Column(name = "compra_id")
    private UUID compraId;
    @Column(name = "usuario_id")
    private UUID usuarioId;
    private BigDecimal valor;
    @Column(name = "confirmada_em")
    private Instant confirmadaEm;

    protected CompraConfirmadaLocal() {
    }

    public CompraConfirmadaLocal(UUID compraId, UUID usuarioId, BigDecimal valor, Instant confirmadaEm) {
        this.compraId = compraId;
        this.usuarioId = usuarioId;
        this.valor = valor;
        this.confirmadaEm = confirmadaEm;
    }

    public UUID compraId() {
        return compraId;
    }

    public BigDecimal valor() {
        return valor;
    }

    public Instant confirmadaEm() {
        return confirmadaEm;
    }
}
