package br.pucminas.pulso.aulas.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** RN11: no new reservations until fim. Access to the gym is not affected. */
@Entity
@Table(schema = "aulas", name = "penalidade_reserva")
public class PenalidadeReserva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fim;

    protected PenalidadeReserva() {
    }

    public PenalidadeReserva(Long alunoId, Instant inicio, Instant fim) {
        this.alunoId = alunoId;
        this.inicio = inicio;
        this.fim = fim;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }
}
