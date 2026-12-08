package br.pucminas.volta.cashback.dominio;

import br.pucminas.volta.eventos.antifraude.Resultado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A fraud evaluation (or review) that arrived before the purchase it is about. */
@Entity
@Table(name = "avaliacao_antecipada")
public class AvaliacaoAntecipada {

    @Id
    @Column(name = "compra_id")
    private UUID compraId;
    @Enumerated(EnumType.STRING)
    private Resultado resultado;
    @Column(name = "analise_aprovada")
    private Boolean analiseAprovada;
    @Column(name = "recebida_em")
    private Instant recebidaEm;

    protected AvaliacaoAntecipada() {
    }

    public AvaliacaoAntecipada(UUID compraId, Instant recebidaEm) {
        this.compraId = compraId;
        this.recebidaEm = recebidaEm;
    }

    public void anotarResultado(Resultado resultado) {
        this.resultado = resultado;
    }

    public void anotarAnalise(boolean aprovada) {
        this.analiseAprovada = aprovada;
    }

    public Resultado resultado() {
        return resultado;
    }

    public Boolean analiseAprovada() {
        return analiseAprovada;
    }
}
