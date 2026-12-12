package br.pucminas.navalha.modelo.entidades;

import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.Instant;

/** RF05: a period in which the professional takes no bookings (day off, doctor, course). */
@Entity
public class Bloqueio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Profissional profissional;

    private Instant inicio;
    private Instant fim;
    private String motivo;

    protected Bloqueio() {
    }

    public Bloqueio(Profissional profissional, Instant inicio, Instant fim, String motivo) {
        if (!inicio.isBefore(fim)) {
            throw new RegraNegocioException("O fim do bloqueio precisa ser depois do início.");
        }
        this.profissional = profissional;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
    }

    public Long getId() {
        return id;
    }

    public Profissional getProfissional() {
        return profissional;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public String getMotivo() {
        return motivo;
    }
}
