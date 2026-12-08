package br.pucminas.pulso.aulas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;

/** A class on the schedule of a unit. */
@Entity
@Table(schema = "aulas", name = "aula")
public class Aula {

    /** RN06: reservations open 48 hours before the start and close at the start. */
    static final Duration ABERTURA_DA_RESERVA = Duration.ofHours(48);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "modalidade_id")
    private Modalidade modalidade;

    @Column(name = "unidade_id", nullable = false)
    private Long unidadeId;

    @Column(nullable = false)
    private String professor;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private int capacidade;

    @Column(nullable = false)
    private String status;

    @Version
    private long versao;

    protected Aula() {
    }

    public Aula(Modalidade modalidade, Long unidadeId, String professor, Instant inicio, int capacidade) {
        this.modalidade = modalidade;
        this.unidadeId = unidadeId;
        this.professor = professor;
        this.inicio = inicio;
        this.capacidade = capacidade;
        this.status = "AGENDADA";
    }

    public boolean reservaAberta(Instant agora) {
        return !agora.isBefore(inicio.minus(ABERTURA_DA_RESERVA)) && agora.isBefore(inicio);
    }

    public Instant fim() {
        return inicio.plus(Duration.ofMinutes(modalidade.getDuracaoMin()));
    }

    public boolean comecou(Instant agora) {
        return !agora.isBefore(inicio);
    }

    public boolean terminou(Instant agora) {
        return !agora.isBefore(fim());
    }

    public boolean encerrada() {
        return "ENCERRADA".equals(status);
    }

    public void encerrar() {
        status = "ENCERRADA";
    }

    public Long getId() {
        return id;
    }

    public Modalidade getModalidade() {
        return modalidade;
    }

    public Long getUnidadeId() {
        return unidadeId;
    }

    public String getProfessor() {
        return professor;
    }

    public Instant getInicio() {
        return inicio;
    }

    public int getCapacidade() {
        return capacidade;
    }

    public String getStatus() {
        return status;
    }
}
