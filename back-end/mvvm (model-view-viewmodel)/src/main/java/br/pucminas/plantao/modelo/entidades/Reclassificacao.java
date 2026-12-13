package br.pucminas.plantao.modelo.entidades;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** RF03 and RN06: a new assessment of a waiting patient. When {@code de} equals {@code para}, the colour was kept. */
@Entity
@Table(name = "reclassificacao")
public class Reclassificacao {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    @Enumerated(EnumType.STRING)
    private Cor corDe;

    @Enumerated(EnumType.STRING)
    private Cor corPara;

    private String justificativa;

    private String enfermeiro;

    private Instant em;

    protected Reclassificacao() {
    }

    Reclassificacao(Atendimento atendimento, Cor corDe, Cor corPara, String justificativa, String enfermeiro,
                    Instant em) {
        this.id = UUID.randomUUID();
        this.atendimento = atendimento;
        this.corDe = corDe;
        this.corPara = corPara;
        this.justificativa = justificativa;
        this.enfermeiro = enfermeiro;
        this.em = em;
    }

    public Cor getCorDe() {
        return corDe;
    }

    public Cor getCorPara() {
        return corPara;
    }

    public String getJustificativa() {
        return justificativa;
    }

    public String getEnfermeiro() {
        return enfermeiro;
    }

    public Instant getEm() {
        return em;
    }
}
