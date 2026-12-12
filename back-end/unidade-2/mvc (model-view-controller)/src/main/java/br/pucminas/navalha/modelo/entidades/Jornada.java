package br.pucminas.navalha.modelo.entidades;

import br.pucminas.navalha.modelo.excecoes.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** RF04: the working hours of one professional on one day of the week, with an optional pause. */
@Entity
public class Jornada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Profissional profissional;

    @Column(name = "dia_semana")
    @Convert(converter = DiaDaSemanaConverter.class)
    private DayOfWeek dia;

    private LocalTime inicio;
    private LocalTime fim;
    private LocalTime pausaInicio;
    private LocalTime pausaFim;

    protected Jornada() {
    }

    Jornada(Profissional profissional, DayOfWeek dia, LocalTime inicio, LocalTime fim,
            LocalTime pausaInicio, LocalTime pausaFim) {
        exigirHorariosValidos(inicio, fim, pausaInicio, pausaFim);
        this.profissional = profissional;
        this.dia = dia;
        this.inicio = inicio;
        this.fim = fim;
        this.pausaInicio = pausaInicio;
        this.pausaFim = pausaFim;
    }

    private static void exigirHorariosValidos(LocalTime inicio, LocalTime fim, LocalTime pausaInicio, LocalTime pausaFim) {
        if (!inicio.isBefore(fim)) {
            throw new RegraNegocioException("O fim da jornada precisa ser depois do início.");
        }
        if ((pausaInicio == null) != (pausaFim == null)) {
            throw new RegraNegocioException("Informe o início e o fim da pausa, ou nenhum dos dois.");
        }
        if (pausaInicio != null && (pausaInicio.isBefore(inicio) || !pausaInicio.isBefore(pausaFim) || pausaFim.isAfter(fim))) {
            throw new RegraNegocioException("A pausa precisa ficar dentro da jornada.");
        }
    }

    public boolean temPausa() {
        return pausaInicio != null;
    }

    public DayOfWeek getDia() {
        return dia;
    }

    public LocalTime getInicio() {
        return inicio;
    }

    public LocalTime getFim() {
        return fim;
    }

    public LocalTime getPausaInicio() {
        return pausaInicio;
    }

    public LocalTime getPausaFim() {
        return pausaFim;
    }
}
