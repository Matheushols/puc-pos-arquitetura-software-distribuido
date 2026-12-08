package br.pucminas.pulso.acesso.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** RN15: every pass attempt, allowed or not, online or from the local list. */
@Entity
@Table(schema = "acesso", name = "passagem")
public class Passagem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "catraca_id", nullable = false)
    private Long catracaId;

    @Column(name = "aluno_id")
    private Long alunoId;

    @Column(name = "ocorrida_em", nullable = false)
    private Instant ocorridaEm;

    @Column(nullable = false)
    private String decisao;

    @Enumerated(EnumType.STRING)
    private Motivo motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ModoDecisao modo;

    protected Passagem() {
    }

    public Passagem(Long catracaId, Long alunoId, Instant ocorridaEm, boolean liberada, Motivo motivo, ModoDecisao modo) {
        this.catracaId = catracaId;
        this.alunoId = alunoId;
        this.ocorridaEm = ocorridaEm;
        this.decisao = liberada ? "LIBERADA" : "NEGADA";
        this.motivo = motivo;
        this.modo = modo;
    }

    public Long getId() {
        return id;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public Instant getOcorridaEm() {
        return ocorridaEm;
    }

    public String getDecisao() {
        return decisao;
    }

    public Motivo getMotivo() {
        return motivo;
    }

    public ModoDecisao getModo() {
        return modo;
    }
}
