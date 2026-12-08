package br.pucminas.pulso.matriculas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** A freeze of an enrollment (RN04). */
@Entity
@Table(schema = "matriculas", name = "congelamento")
public class Congelamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "matricula_id", nullable = false)
    private Long matriculaId;

    @Column(nullable = false)
    private LocalDate inicio;

    @Column(nullable = false)
    private LocalDate fim;

    @Column(nullable = false)
    private String motivo;

    protected Congelamento() {
    }

    public Congelamento(Long matriculaId, Periodo periodo, String motivo) {
        this.matriculaId = matriculaId;
        this.inicio = periodo.inicio();
        this.fim = periodo.fim();
        this.motivo = motivo;
    }

    public Periodo periodo() {
        return new Periodo(inicio, fim);
    }

    /** Early unfreeze: the freeze ends the day before and returns the days it did not use. */
    public int encerrarAntes(LocalDate hoje) {
        if (!usouDiasAntesDe(hoje)) {
            throw new IllegalStateException("Um congelamento que começa hoje é desfeito, não encerrado.");
        }
        int naoUsados = new Periodo(hoje, fim).dias();
        this.fim = hoje.minusDays(1);
        return naoUsados;
    }

    public boolean usouDiasAntesDe(LocalDate dia) {
        return inicio.isBefore(dia);
    }

    public Long getId() {
        return id;
    }

    public Long getMatriculaId() {
        return matriculaId;
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public LocalDate getFim() {
        return fim;
    }

    public String getMotivo() {
        return motivo;
    }
}
