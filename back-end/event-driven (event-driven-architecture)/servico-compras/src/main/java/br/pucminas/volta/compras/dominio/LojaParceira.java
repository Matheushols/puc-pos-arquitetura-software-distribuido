package br.pucminas.volta.compras.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/** A partner store: its cashback percentage, the cap per purchase and the secret that signs its webhooks. */
@Entity
@Table(name = "loja_parceira")
public class LojaParceira {

    @Id
    private UUID id;
    private String nome;
    /** Percentage: 6.00 means 6%. */
    private BigDecimal percentual;
    private BigDecimal teto;
    @Column(name = "segredo_webhook_cifrado")
    private String segredoWebhookCifrado;
    private boolean ativa;

    protected LojaParceira() {
    }

    public LojaParceira(UUID id, String nome, BigDecimal percentual, BigDecimal teto, String segredoWebhookCifrado) {
        this.id = id;
        this.nome = nome;
        this.percentual = percentual;
        this.teto = teto;
        this.segredoWebhookCifrado = segredoWebhookCifrado;
        this.ativa = true;
    }

    public UUID id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public BigDecimal percentual() {
        return percentual;
    }

    public BigDecimal teto() {
        return teto;
    }

    public String segredoWebhookCifrado() {
        return segredoWebhookCifrado;
    }

    public boolean ativa() {
        return ativa;
    }
}
