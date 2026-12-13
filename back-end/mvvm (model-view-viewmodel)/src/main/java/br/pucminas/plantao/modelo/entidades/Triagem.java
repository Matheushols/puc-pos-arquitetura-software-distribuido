package br.pucminas.plantao.modelo.entidades;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** RF02: the nurse's assessment, part of the visit. The colour is the nurse's decision, never the system's. */
@Entity
@Table(name = "triagem")
public class Triagem {

    @Id
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    private String queixaPrincipal;

    @Embedded
    private SinaisVitais sinais;

    @Enumerated(EnumType.STRING)
    private Cor cor;

    private String enfermeiro;

    private Instant concluidaEm;

    protected Triagem() {
    }

    public Triagem(String queixaPrincipal, SinaisVitais sinais, Cor cor, String enfermeiro, Instant concluidaEm) {
        this.id = UUID.randomUUID();
        this.queixaPrincipal = queixaPrincipal;
        this.sinais = sinais == null ? SinaisVitais.nenhum() : sinais;
        this.cor = cor;
        this.enfermeiro = enfermeiro;
        this.concluidaEm = concluidaEm;
    }

    void pertencerA(Atendimento atendimento) {
        this.atendimento = atendimento;
    }

    public String getQueixaPrincipal() {
        return queixaPrincipal;
    }

    public SinaisVitais getSinais() {
        return sinais == null ? SinaisVitais.nenhum() : sinais;
    }

    public Cor getCor() {
        return cor;
    }

    public String getEnfermeiro() {
        return enfermeiro;
    }

    public Instant getConcluidaEm() {
        return concluidaEm;
    }
}
