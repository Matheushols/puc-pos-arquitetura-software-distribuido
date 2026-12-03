package br.pucminas.rango.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "historico_status")
public class HistoricoStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_anterior", length = 20)
    private StatusPedido statusAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_novo", nullable = false, length = 20)
    private StatusPedido statusNovo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AtorStatus ator;

    @Column(name = "ocorrido_em", nullable = false)
    private Instant ocorridoEm;

    protected HistoricoStatus() {
    }

    HistoricoStatus(Pedido pedido, StatusPedido statusAnterior, StatusPedido statusNovo,
                    AtorStatus ator, Instant ocorridoEm) {
        this.pedido = pedido;
        this.statusAnterior = statusAnterior;
        this.statusNovo = statusNovo;
        this.ator = ator;
        this.ocorridoEm = ocorridoEm;
    }

    public Long getId() {
        return id;
    }

    public StatusPedido getStatusAnterior() {
        return statusAnterior;
    }

    public StatusPedido getStatusNovo() {
        return statusNovo;
    }

    public AtorStatus getAtor() {
        return ator;
    }

    public Instant getOcorridoEm() {
        return ocorridoEm;
    }
}
